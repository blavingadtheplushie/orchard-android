package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.AccountRepository
import ink.blavingad.orchard.data.model.CreateDatabaseRequest
import ink.blavingad.orchard.data.model.CreateProjectRequest
import ink.blavingad.orchard.data.model.DatabaseSummary
import ink.blavingad.orchard.data.model.DeploymentSummary
import ink.blavingad.orchard.data.model.Organization
import ink.blavingad.orchard.data.model.Project
import ink.blavingad.orchard.data.model.UpdateProjectRequest
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.ensureOk
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.EntityGlyph
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.SectionHeader
import ink.blavingad.orchard.ui.StatusKind
import ink.blavingad.orchard.ui.Tag
import ink.blavingad.orchard.ui.statusKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

// =================================================================== project

data class ProjectUi(
    val loading: Boolean = true,
    val error: String? = null,
    val project: Project? = null,
    val apps: List<DeploymentSummary> = emptyList(),
    val databases: List<DatabaseSummary> = emptyList(),
)

@HiltViewModel
class ProjectViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    val projectId: String = checkNotNull(savedStateHandle["projectId"])

    private val _state = MutableStateFlow(ProjectUi())
    val state: StateFlow<ProjectUi> = _state

    init { load() }

    fun load(quiet: Boolean = false) {
        if (!quiet) _state.value = _state.value.copy(loading = _state.value.project == null, error = null)
        viewModelScope.launch {
            try {
                val api = apiFactory.api()
                val overview = api.overview()
                val fromOverview = overview.projects.firstOrNull { it.id == projectId }
                val project = runCatching { api.project(projectId) }.getOrNull() ?: fromOverview
                    ?: error("Project not found")
                _state.value = ProjectUi(
                    loading = false,
                    project = project.copy(
                        organization = project.organization
                            ?: overview.organizations.firstOrNull { it.id == project.organizationId },
                        canEdit = project.canEdit || fromOverview?.canEdit == true,
                    ),
                    apps = overview.deployments.filter { it.project?.id == projectId }.sortedBy { it.label.lowercase() },
                    databases = overview.databases.filter { it.project?.id == projectId }.sortedBy { it.name.lowercase() },
                )
            } catch (e: Exception) {
                if (!quiet || _state.value.project == null) {
                    _state.value = _state.value.copy(loading = false, error = e.friendly())
                }
            }
        }
    }

    fun update(name: String, description: String) = action("edit", "Project updated", { load(true) }) {
        apiFactory.api().updateProject(projectId, UpdateProjectRequest(name.trim(), description.trim())).ensureOk()
    }

    fun delete(onDone: () -> Unit) = action("delete", "Project deleted", { onDone() }) {
        apiFactory.api().deleteProject(projectId).ensureOk()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ProjectScreen(
    onBack: () -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenDatabase: (String) -> Unit,
    onDeployNew: (String) -> Unit,
    onCreateDatabase: (String) -> Unit,
    onOpenTemplates: (String) -> Unit,
    viewModel: ProjectViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    var editing by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var fabOpen by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) { delay(15_000); viewModel.load(quiet = true) }
    }

    val project = state.project
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(project?.name ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = {
                    if (busy != null) LoadingIndicator(Modifier.size(32.dp))
                    IconButton(onClick = { viewModel.load() }) { Icon(Icons.Outlined.Refresh, "Refresh") }
                    if (project != null) Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text("Edit") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menu = false; editing = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Delete project") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                onClick = { menu = false; deleting = true },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            if (project != null) {
                FloatingActionButtonMenu(
                    expanded = fabOpen,
                    button = {
                        ToggleFloatingActionButton(checked = fabOpen, onCheckedChange = { fabOpen = it }) {
                            val icon = if (checkedProgress > 0.5f) Icons.Outlined.Close else Icons.Outlined.Add
                            Icon(icon, "Add", Modifier.animateIcon({ checkedProgress }))
                        }
                    },
                ) {
                    FloatingActionButtonMenuItem(
                        onClick = { fabOpen = false; onDeployNew(project.id) },
                        icon = { Icon(Icons.Outlined.RocketLaunch, null) },
                        text = { Text("Deploy an app") },
                    )
                    FloatingActionButtonMenuItem(
                        onClick = { fabOpen = false; onOpenTemplates(project.id) },
                        icon = { Icon(Icons.Outlined.Extension, null) },
                        text = { Text("Deploy a template") },
                    )
                    FloatingActionButtonMenuItem(
                        onClick = { fabOpen = false; onCreateDatabase(project.id) },
                        icon = { Icon(Icons.Outlined.Storage, null) },
                        text = { Text("New database") },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> LoadingState(label = "Loading project")
                state.error != null && project == null -> ErrorState(state.error.orEmpty(), onRetry = { viewModel.load() })
                project != null -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "hero") { ProjectHero(project, state.apps, state.databases) }
                    item(key = "apps-h") { SectionHeader("Apps · ${state.apps.size}") }
                    if (state.apps.isEmpty()) item(key = "apps-empty") {
                        EmptyState(
                            Icons.Outlined.RocketLaunch,
                            "No apps yet",
                            "Deploy from a GitHub repository or a container image.",
                            actionLabel = "Deploy an app",
                            onAction = { onDeployNew(project.id) },
                        )
                    }
                    items(state.apps, key = { "a" + it.id }) { AppRow(it, showProject = false) { onOpenApp(it.id) } }
                    item(key = "db-h") { SectionHeader("Databases · ${state.databases.size}") }
                    if (state.databases.isEmpty()) item(key = "db-empty") {
                        OutlinedCard(onClick = { onCreateDatabase(project.id) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.Storage, null)
                                Spacer(Modifier.width(12.dp))
                                Text("Add a Postgres database", style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    items(state.databases, key = { "d" + it.id }) { DatabaseRow(it) { onOpenDatabase(it.id) } }
                }
            }
        }
    }

    if (editing && project != null) {
        var name by remember { mutableStateOf(project.name) }
        var description by remember { mutableStateOf(project.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Edit project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(description, { description = it }, label = { Text("Description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(enabled = name.isNotBlank(), onClick = { editing = false; viewModel.update(name, description) }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
    if (deleting && project != null) {
        ConfirmDialog(
            title = "Delete ${project.name}?",
            text = if (state.apps.isNotEmpty() || state.databases.isNotEmpty())
                "This deletes ${state.apps.size} app(s) and ${state.databases.size} database(s) with it. It can't be undone."
            else "This can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            requireText = project.name,
            icon = Icons.Outlined.Delete,
            onConfirm = { deleting = false; viewModel.delete(onBack) },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun ProjectHero(project: Project, apps: List<DeploymentSummary>, dbs: List<DatabaseSummary>) {
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EntityGlyph(project.name, size = 56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                project.organization?.name?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        project.description?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium)
        }
        val failing = apps.count { statusKind(it.status) == StatusKind.FAILED }
        val running = apps.count { statusKind(it.status) == StatusKind.HEALTHY }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Tag("$running/${apps.size} running", icon = Icons.Outlined.CheckCircle)
            if (failing > 0) Tag(
                "$failing failing",
                icon = Icons.Outlined.ErrorOutline,
                color = MaterialTheme.colorScheme.onErrorContainer,
                container = MaterialTheme.colorScheme.errorContainer,
            )
            if (dbs.isNotEmpty()) Tag("${dbs.size} db", icon = Icons.Outlined.Storage)
        }
    }
}

// ============================================================ create project

data class CreateProjectUi(
    val orgs: List<Organization> = emptyList(),
    val selectedOrg: String? = null,
    val loading: Boolean = true,
    val error: String? = null,
)

@HiltViewModel
class CreateProjectViewModel @Inject constructor(
    private val apiFactory: ApiFactory,
    private val accounts: AccountRepository,
) : OrchardViewModel() {
    private val _state = MutableStateFlow(CreateProjectUi())
    val state: StateFlow<CreateProjectUi> = _state

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val overview = apiFactory.api().overview()
                val slug = accounts.activeOrgSlug.first()
                val preferred = overview.organizations.firstOrNull { it.slug == slug }
                    ?: overview.organizations.firstOrNull { it.id == accounts.activeAccount.first()?.orgId }
                    ?: overview.organizations.firstOrNull()
                _state.value = CreateProjectUi(overview.organizations, preferred?.id, loading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.friendly())
            }
        }
    }

    fun selectOrg(id: String) { _state.value = _state.value.copy(selectedOrg = id) }

    fun create(name: String, description: String, onCreated: (String) -> Unit) {
        val org = _state.value.selectedOrg ?: return say("Pick an organization")
        var created: String? = null
        action("create", "Project created", after = { created?.let(onCreated) }) {
            created = apiFactory.api().createProject(
                CreateProjectRequest(org, name.trim(), description.trim().ifBlank { null }),
            ).id
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CreateProjectScreen(
    onCreated: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: CreateProjectViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }

    FormScaffold(
        title = "New project",
        onCancel = onCancel,
        snackbar = snackbar,
        busy = busy != null,
        submitLabel = "Create project",
        submitEnabled = name.isNotBlank() && state.selectedOrg != null,
        onSubmit = { viewModel.create(name, description, onCreated) },
    ) {
        Text(
            "A project groups the apps and databases that make up one thing you run.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description (optional)") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth(),
        )
        when {
            state.loading -> LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            state.error != null -> ErrorState(state.error.orEmpty(), onRetry = viewModel::load)
            state.orgs.size > 1 -> {
                Text("Organization", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.orgs.forEach { org ->
                        FilterChip(
                            selected = org.id == state.selectedOrg,
                            onClick = { viewModel.selectOrg(org.id) },
                            label = { Text(org.name) },
                        )
                    }
                }
            }
            state.orgs.size == 1 -> Text(
                "In ${state.orgs.first().name}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// =========================================================== create database

@HiltViewModel
class CreateDatabaseViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    private val projectId: String = checkNotNull(savedStateHandle["projectId"])

    fun create(name: String, storage: String?, onCreated: (String) -> Unit) {
        var id: String? = null
        action("create", "Database is being provisioned", after = { id?.let(onCreated) }) {
            id = apiFactory.api().createDatabase(projectId, CreateDatabaseRequest(name.trim(), storage)).id
        }
    }
}

private val STORAGE = listOf("1Gi", "5Gi", "10Gi", "20Gi")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CreateDatabaseScreen(
    onCreated: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: CreateDatabaseViewModel = hiltViewModel(),
) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    var name by rememberSaveable { mutableStateOf("") }
    var storage by rememberSaveable { mutableStateOf<String?>(null) }
    val valid = name.matches(Regex("[a-z0-9]([a-z0-9-]{0,40}[a-z0-9])?"))

    FormScaffold(
        title = "New database",
        onCancel = onCancel,
        snackbar = snackbar,
        busy = busy != null,
        submitLabel = "Create database",
        submitEnabled = valid,
        onSubmit = { viewModel.create(name, storage, onCreated) },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Storage, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Text("PostgreSQL, managed by Orchard, with backups.", style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.lowercase().replace(' ', '-') },
            label = { Text("Name") },
            singleLine = true,
            isError = name.isNotEmpty() && !valid,
            supportingText = { Text("Lowercase letters, digits and dashes.") },
            modifier = Modifier.fillMaxWidth(),
        )
        Text("Storage", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = storage == null, onClick = { storage = null }, label = { Text("Default") })
            STORAGE.forEach { s ->
                FilterChip(selected = storage == s, onClick = { storage = s }, label = { Text(s.replace("Gi", " GB")) })
            }
        }
    }
}

// ================================================================ shared form

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FormScaffold(
    title: String,
    onCancel: () -> Unit,
    snackbar: SnackbarHostState,
    busy: Boolean,
    submitLabel: String,
    submitEnabled: Boolean,
    onSubmit: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Outlined.Close, "Cancel") } },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp)) {
                    Button(
                        onClick = onSubmit,
                        enabled = submitEnabled && !busy,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        if (busy) LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary)
                        else Text(submitLabel, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}
