package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.Database
import ink.blavingad.orchard.data.model.DatabaseBackup
import ink.blavingad.orchard.data.model.DatabaseConnection
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.ensureOk
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.EntityGlyph
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.InfoRow
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.StatusBadge
import ink.blavingad.orchard.ui.StatusDot
import ink.blavingad.orchard.ui.StatusKind
import ink.blavingad.orchard.ui.copyToClipboard
import ink.blavingad.orchard.ui.formatBytes
import ink.blavingad.orchard.ui.relativeTime
import ink.blavingad.orchard.ui.screens.app.CardTitle
import ink.blavingad.orchard.ui.statusKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DatabaseUi(
    val loading: Boolean = true,
    val error: String? = null,
    val database: Database? = null,
    val connection: DatabaseConnection? = null,
    val connectionLoading: Boolean = false,
    val backups: List<DatabaseBackup>? = null,
    val backupsError: String? = null,
)

@HiltViewModel
class DatabaseViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    private val id: String = checkNotNull(savedStateHandle["databaseId"])
    private val _state = MutableStateFlow(DatabaseUi())
    val state: StateFlow<DatabaseUi> = _state

    init { load() }

    fun load(quiet: Boolean = false) {
        if (!quiet) _state.value = _state.value.copy(loading = _state.value.database == null, error = null)
        viewModelScope.launch {
            try {
                val db = apiFactory.api().database(id)
                _state.value = _state.value.copy(loading = false, database = db, error = null)
            } catch (e: Exception) {
                if (!quiet || _state.value.database == null) _state.value = _state.value.copy(loading = false, error = e.friendly())
            }
        }
        loadBackups()
    }

    fun loadBackups() = viewModelScope.launch {
        runCatching { apiFactory.api().databaseBackups(id) }
            .onSuccess { _state.value = _state.value.copy(backups = it.sortedByDescending { b -> b.createdAt }, backupsError = null) }
            .onFailure { _state.value = _state.value.copy(backupsError = it.friendly()) }
    }

    fun revealConnection() {
        if (_state.value.connection != null) {
            _state.value = _state.value.copy(connection = null)
            return
        }
        _state.value = _state.value.copy(connectionLoading = true)
        viewModelScope.launch {
            runCatching { apiFactory.api().databaseConnection(id) }
                .onSuccess { _state.value = _state.value.copy(connection = it, connectionLoading = false) }
                .onFailure { _state.value = _state.value.copy(connectionLoading = false); say(it.friendly()) }
        }
    }

    fun start() = action("start", "Starting", { load(true) }) { apiFactory.api().startDatabase(id).ensureOk() }
    fun stop() = action("stop", "Stopping", { load(true) }) { apiFactory.api().stopDatabase(id).ensureOk() }
    fun restart() = action("restart", "Restarting", { load(true) }) { apiFactory.api().restartDatabase(id).ensureOk() }
    fun backup() = action("backup", "Backup started", { loadBackups() }) { apiFactory.api().createBackup(id).ensureOk() }
    fun delete(onDone: () -> Unit) = action("delete", "Database deleted", { onDone() }) { apiFactory.api().deleteDatabase(id).ensureOk() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DatabaseScreen(onBack: () -> Unit, viewModel: DatabaseViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    var confirm by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(Unit) { while (true) { delay(10_000); viewModel.load(quiet = true) } }

    val db = state.database
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(db?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = {
                    if (busy != null) LoadingIndicator(Modifier.size(32.dp))
                    IconButton(onClick = { viewModel.load() }) { Icon(Icons.Outlined.Refresh, "Refresh") }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> LoadingState(label = "Loading database")
                db == null -> ErrorState(state.error ?: "Not found", onRetry = { viewModel.load() })
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 48.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "hero") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                EntityGlyph(db.name, size = 56.dp)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(db.name, style = MaterialTheme.typography.headlineSmall)
                                    Text(
                                        listOfNotNull("PostgreSQL ${db.pgMajor ?: ""}".trim(), db.project?.name).joinToString(" · "),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                StatusBadge(db.status)
                            }
                            val kind = statusKind(db.status)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (kind == StatusKind.STOPPED) {
                                    Button(onClick = viewModel::start, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                                        Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Start")
                                    }
                                } else {
                                    FilledTonalButton(onClick = { confirm = "restart" }, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                                        Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Restart")
                                    }
                                    OutlinedButton(onClick = { confirm = "stop" }, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                                        Icon(Icons.Outlined.Stop, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Stop")
                                    }
                                }
                            }
                        }
                    }
                    item(key = "usage") {
                        OrchardCard {
                            CardTitle("Storage", Icons.Outlined.Storage)
                            val used = db.volumeUsedBytes ?: db.sizeBytes
                            val cap = db.volumeCapacityBytes
                            if (used != null && cap != null && cap > 0) {
                                val f = (used.toFloat() / cap).coerceIn(0f, 1f)
                                LinearWavyProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                                Text("${formatBytes(used)} of ${formatBytes(cap)} used", style = MaterialTheme.typography.bodyMedium)
                            } else {
                                InfoRow("Size", db.sizeBytes?.let(::formatBytes) ?: db.storageSize ?: "—")
                            }
                            db.storageSize?.let { InfoRow("Volume", it) }
                            db.connections?.let { InfoRow("Connections", "$it") }
                            db.mode?.let { InfoRow("Mode", it) }
                            db.createdAt?.let { InfoRow("Created", relativeTime(it) ?: it) }
                        }
                    }
                    item(key = "conn") {
                        OrchardCard {
                            CardTitle("Connection", Icons.Outlined.Link)
                            val c = state.connection
                            if (c == null) {
                                Text(
                                    "Credentials stay hidden until you ask for them.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                FilledTonalButton(onClick = viewModel::revealConnection, enabled = !state.connectionLoading, shapes = ButtonDefaults.shapes()) {
                                    Icon(Icons.Outlined.Visibility, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                                    Text(if (state.connectionLoading) "Loading…" else "Show credentials")
                                }
                            } else {
                                c.host?.let { InfoRow("Host", it, monospace = true, copyable = true) }
                                c.port?.let { InfoRow("Port", "$it", monospace = true) }
                                c.database?.let { InfoRow("Database", it, monospace = true, copyable = true) }
                                c.user?.let { InfoRow("User", it, monospace = true, copyable = true) }
                                c.password?.let { InfoRow("Password", it, monospace = true, copyable = true) }
                                c.connectionString?.let { ConnString("Internal URL (from your apps)", it, context) }
                                c.publicConnectionString?.let { ConnString("Public URL", it, context) }
                                TextButton(onClick = viewModel::revealConnection) { Text("Hide") }
                            }
                        }
                    }
                    item(key = "backups-h") {
                        OrchardCard {
                            CardTitle("Backups", Icons.Outlined.Backup, trailing = state.backups?.size?.toString())
                            FilledTonalButton(onClick = viewModel::backup, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Back up now")
                            }
                            state.backupsError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            if (state.backups?.isEmpty() == true) Text(
                                "No backups yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            state.backups.orEmpty().take(30).forEach { b -> BackupRow(b) }
                        }
                    }
                    item(key = "danger") {
                        OrchardCard(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)) {
                            CardTitle("Danger zone", Icons.Outlined.WarningAmber)
                            Text(
                                if (db.deletionProtection) "Deletion protection is on. Turn it off on the web first."
                                else "Deleting destroys the data and its backups.",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Button(
                                onClick = { confirm = "delete" },
                                enabled = busy == null && !db.deletionProtection,
                                colors = ButtonDefaults.buttonColors(MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.onError),
                                shapes = ButtonDefaults.shapes(),
                            ) { Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Delete database") }
                        }
                    }
                }
            }
        }
    }

    when (confirm) {
        "stop" -> ConfirmDialog("Stop ${db?.name}?", "Apps using it lose their connection until you start it again.", "Stop",
            onConfirm = { confirm = null; viewModel.stop() }, onDismiss = { confirm = null }, icon = Icons.Outlined.Stop)
        "restart" -> ConfirmDialog("Restart ${db?.name}?", "Open connections are dropped for a few seconds.", "Restart",
            onConfirm = { confirm = null; viewModel.restart() }, onDismiss = { confirm = null }, icon = Icons.Outlined.RestartAlt)
        "delete" -> ConfirmDialog("Delete ${db?.name}?", "All data is lost. This can't be undone.", "Delete",
            onConfirm = { confirm = null; viewModel.delete(onBack) }, onDismiss = { confirm = null },
            destructive = true, requireText = db?.name, icon = Icons.Outlined.Delete)
    }
}

@Composable
private fun ConnString(label: String, value: String, context: android.content.Context) {
    Column(Modifier.padding(top = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { copyToClipboard(context, label, value) }) { Icon(Icons.Outlined.ContentCopy, "Copy") }
        }
    }
}

@Composable
private fun BackupRow(b: DatabaseBackup) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        StatusDot(
            when (b.status.lowercase()) {
                "completed", "succeeded", "success" -> "running"
                "failed", "error" -> "failed"
                "running", "pending", "in_progress" -> "pending"
                else -> b.status
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(b.label ?: relativeTime(b.createdAt) ?: b.id, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            Text(
                listOfNotNull(b.type, b.status.lowercase(), b.sizeBytes?.let(::formatBytes), relativeTime(b.createdAt).takeIf { b.label != null })
                    .joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            b.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 2) }
        }
    }
}
