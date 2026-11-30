package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.BuildRun
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.data.model.EnvVar
import ink.blavingad.orchard.data.model.LogEntry
import ink.blavingad.orchard.data.model.ScaleRequest
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.ui.BuildProgress
import ink.blavingad.orchard.ui.InfoRow
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.SectionHeader
import ink.blavingad.orchard.ui.StatusChip
import ink.blavingad.orchard.ui.relativeTime
import ink.blavingad.orchard.ui.statusKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AppDetailUiState(
    val loading: Boolean = true,
    val deployment: Deployment? = null,
    val error: String? = null,
    val actionBusy: Boolean = false,
    val snackbar: String? = null,
)

@HiltViewModel
class AppDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : ViewModel() {

    val deploymentId: String = checkNotNull(savedStateHandle["deploymentId"])

    private val _state = MutableStateFlow(AppDetailUiState())
    val state: StateFlow<AppDetailUiState> = _state

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs

    private val _builds = MutableStateFlow<List<BuildRun>>(emptyList())
    val builds: StateFlow<List<BuildRun>> = _builds

    private val _env = MutableStateFlow<List<EnvVar>>(emptyList())
    val env: StateFlow<List<EnvVar>> = _env

    private var pollJob: Job? = null

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val api = apiFactory.api()
                val deployment = api.deployment(deploymentId)
                _state.value = AppDetailUiState(loading = false, deployment = deployment)
                loadAux(api)
                startPolling()
            } catch (e: Exception) {
                _state.value = AppDetailUiState(
                    loading = false,
                    error = e.message ?: "Could not load app",
                )
            }
        }
    }

    private suspend fun loadAux(api: ink.blavingad.orchard.data.remote.OrchardApi) {
        runCatching { _builds.value = api.buildRuns(deploymentId) }
        runCatching { _env.value = api.env(deploymentId).env }
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            while (isActive) {
                delay(10_000)
                runCatching {
                    val api = apiFactory.api()
                    _state.value = _state.value.copy(
                        deployment = api.deployment(deploymentId)
                    )
                    _builds.value = api.buildRuns(deploymentId)
                }
            }
        }
    }

    fun consumeSnackbar() {
        _state.value = _state.value.copy(snackbar = null)
    }

    private fun action(name: String, block: suspend () -> Unit) {
        if (_state.value.actionBusy) return
        _state.value = _state.value.copy(actionBusy = true)
        viewModelScope.launch {
            try {
                block()
                _state.value = _state.value.copy(
                    actionBusy = false,
                    snackbar = "$name done",
                    deployment = apiFactory.api().deployment(deploymentId),
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    actionBusy = false,
                    snackbar = "$name failed: ${e.message}",
                )
            }
        }
    }

    fun restart() = action("Restart") { apiFactory.api().restart(deploymentId) }
    fun rebuild() = action("Rebuild") { apiFactory.api().rebuild(deploymentId) }
    fun rollback() = action("Rollback") { apiFactory.api().rollback(deploymentId) }
    fun scale(replicas: Int) = action("Scale") { apiFactory.api().scale(deploymentId, ScaleRequest(replicas)) }
    fun stop() = action("Stop") { apiFactory.api().scale(deploymentId, ScaleRequest(0)) }
    fun delete(onDone: () -> Unit) {
        action("Delete") { apiFactory.api().deleteDeployment(deploymentId) }
        onDone()
    }

    fun loadLogs() {
        viewModelScope.launch {
            try {
                val api = apiFactory.api()
                val context = api.logsContext(deploymentId, at = null)
                _logs.value = context.entries
            } catch (e: Exception) {
                _logs.value = listOf(
                    LogEntry(message = "Could not load logs: ${e.message}")
                )
            }
        }
    }

    override fun onCleared() {
        pollJob?.cancel()
        super.onCleared()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppDetailScreen(
    onBack: () -> Unit,
    viewModel: AppDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val builds by viewModel.builds.collectAsState()
    val env by viewModel.env.collectAsState()
    val snackbarHost = remember { SnackbarHostState() }

    var tab by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.snackbar) {
        state.snackbar?.let {
            snackbarHost.showSnackbar(it)
            viewModel.consumeSnackbar()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHost) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            state.deployment?.name ?: "…",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        StatusChip(status = state.deployment?.status)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.load() }) {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete app")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            )

            when {
                state.loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        LoadingIndicator()
                    }
                }
                state.error != null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { viewModel.load() }) { Text("Retry") }
                        }
                    }
                }
                else -> {
                    val dep = state.deployment ?: return@Column
                    PrimaryTabRow(selectedTabIndex = tab) {
                        Tab(selected = tab == 0, onClick = { tab = 0 },
                            text = { Text("Overview") })
                        Tab(selected = tab == 1, onClick = { tab = 1; viewModel.loadLogs() },
                            text = { Text("Logs") })
                        Tab(selected = tab == 2, onClick = { tab = 2 },
                            text = { Text("Builds") })
                        Tab(selected = tab == 3, onClick = { tab = 3 },
                            text = { Text("Settings") })
                    }
                    when (tab) {
                        0 -> OverviewTab(dep, state, viewModel)
                        1 -> LogsTab(logs, viewModel)
                        2 -> BuildsTab(builds)
                        3 -> SettingsTab(dep, env, viewModel, onBack, { confirmDelete = true })
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete app?") },
            text = { Text("This removes \"${state.deployment?.name}\" from Orchard. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.delete { onBack() }
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun OverviewTab(dep: Deployment, state: AppDetailUiState, viewModel: AppDetailViewModel) {
    val uriHandler = LocalUriHandler.current
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OrchardCard {
                SectionHeader("URLs")
                dep.ingresses.forEach { ingress ->
                    val url = ingress.url ?: "https://${ingress.host}/"
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            url,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                        FilledTonalIconButton(
                            onClick = { runCatching { uriHandler.openUri(url) } },
                        ) {
                            Icon(
                                Icons.Outlined.OpenInNew,
                                contentDescription = "Open $url",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                if (dep.ingresses.isEmpty()) {
                    Text(
                        "No public URL",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        item {
            OrchardCard {
                SectionHeader("Actions")
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { viewModel.restart() },
                        enabled = !state.actionBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.RestartAlt, contentDescription = null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Restart")
                    }
                    FilledTonalButton(
                        onClick = { viewModel.rebuild() },
                        enabled = !state.actionBusy,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.RocketLaunch, contentDescription = null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rebuild")
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.rollback() },
                        enabled = !state.actionBusy,
                        modifier = Modifier.weight(1f),
                    ) { Text("Rollback") }
                    OutlinedButton(
                        onClick = { viewModel.stop() },
                        enabled = !state.actionBusy && (dep.replicas ?: 0) > 0,
                        modifier = Modifier.weight(1f),
                    ) { Text("Stop") }
                }
            }
        }
        item {
            OrchardCard {
                SectionHeader("Info")
                Spacer(Modifier.height(4.dp))
                InfoRow("Image", dep.image ?: "-", monospace = true)
                InfoRow("Replicas", "${dep.replicas ?: 0}")
                dep.githubRepo?.let { InfoRow("Repository", it, monospace = true) }
                dep.githubBranch?.let { InfoRow("Branch", it, monospace = true) }
                dep.updatedAt?.let { InfoRow("Updated", relativeTime(it) ?: it) }
            }
        }
    }
}

@Composable
private fun LogsTab(logs: List<LogEntry>, viewModel: AppDetailViewModel) {
    if (logs.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Logs aren't loaded yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = { viewModel.loadLogs() }) { Text("Load logs") }
            }
        }
        return
    }
    val listState = rememberLazyListState()
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        contentPadding = PaddingValues(12.dp),
    ) {
        items(logs.size) { index ->
            val entry = logs[logs.size - 1 - index] // newest first
            Text(
                entry.message ?: entry.raw ?: "",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = when (entry.level?.lowercase()) {
                    "error", "fatal" -> MaterialTheme.colorScheme.error
                    "warn", "warning" -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.padding(vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun BuildsTab(builds: List<BuildRun>) {
    if (builds.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No builds", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(builds, key = { it.id }) { run ->
            OrchardCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        run.status.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        run.triggerType ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusChip(status = run.status)
                if (statusKind(run.status) == ink.blavingad.orchard.ui.StatusKind.BUILDING) BuildProgress()
                run.commitMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                }
                run.branch?.let {
                    Text(
                        "$it @ ${run.commitSha?.take(7) ?: "-"}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    dep: Deployment,
    env: List<EnvVar>,
    viewModel: AppDetailViewModel,
    onBack: () -> Unit,
    onDelete: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            OrchardCard {
                SectionHeader("Environment variables")
                Spacer(Modifier.height(4.dp))
                if (env.isEmpty()) {
                    Text("None", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    env.forEach { variable ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(
                                variable.key,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (variable.secret) "••••••" else (variable.value ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
        item {
            OrchardCard(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            ) {
                Text(
                    "Danger zone",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = onDelete) { Text("Delete app") }
            }
        }
    }
}
