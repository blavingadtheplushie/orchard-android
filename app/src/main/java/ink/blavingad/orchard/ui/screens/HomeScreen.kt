package ink.blavingad.orchard.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.Account
import ink.blavingad.orchard.data.AccountRepository
import ink.blavingad.orchard.data.model.ActiveBuild
import ink.blavingad.orchard.data.model.DatabaseSummary
import ink.blavingad.orchard.data.model.DeploymentSummary
import ink.blavingad.orchard.data.model.Organization
import ink.blavingad.orchard.data.model.Overview
import ink.blavingad.orchard.data.model.Project
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.BuildProgress
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.EntityGlyph
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.SectionHeader
import ink.blavingad.orchard.ui.StatusDot
import ink.blavingad.orchard.ui.StatusKind
import ink.blavingad.orchard.ui.durationBetween
import ink.blavingad.orchard.ui.initials
import ink.blavingad.orchard.ui.statusKind
import ink.blavingad.orchard.ui.statusLabel
import ink.blavingad.orchard.ui.statusPalette
import ink.blavingad.orchard.ui.theme.OrchardTokens
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

data class HomeUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val overview: Overview? = null,
    val active: List<ActiveBuild> = emptyList(),
    val error: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val apiFactory: ApiFactory,
    private val accounts: AccountRepository,
) : OrchardViewModel() {

    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state

    val account: StateFlow<Account?> = accounts.activeAccount
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val orgSlug: StateFlow<String?> = accounts.activeOrgSlug
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = _state.value.overview == null, error = null)
        fetch()
    }

    fun pullRefresh() {
        _state.value = _state.value.copy(refreshing = true)
        fetch()
    }

    /** Quiet refresh for polling: never shows a spinner or an error screen. */
    fun poll() = fetch(quiet = true)

    private fun fetch(quiet: Boolean = false) {
        viewModelScope.launch {
            try {
                val api = apiFactory.api()
                val builds = async { runCatching { api.recentBuilds().active }.getOrDefault(emptyList()) }
                val overview = api.overview()
                _state.value = HomeUiState(loading = false, overview = overview, active = builds.await())
            } catch (e: Exception) {
                if (quiet) return@launch
                if (_state.value.overview != null) {
                    _state.value = _state.value.copy(loading = false, refreshing = false)
                    say(e.friendly())
                } else {
                    _state.value = HomeUiState(loading = false, error = e.friendly())
                }
            }
        }
    }

    fun selectOrg(slug: String?) {
        viewModelScope.launch { accounts.setActiveOrg(slug) }
    }
}

private enum class HomeFilter(val label: String) { ALL("All"), ISSUES("Needs attention"), BUILDING("In progress"), STOPPED("Stopped") }

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenApp: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onOpenDatabase: (String) -> Unit,
    onCreateProject: () -> Unit,
    onDeployNew: (String) -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val orgSlug by viewModel.orgSlug.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)

    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(HomeFilter.ALL) }
    var fabExpanded by rememberSaveable { mutableStateOf(false) }
    var pickProjectForDeploy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(if (state.active.isNotEmpty()) 6_000 else 20_000)
            viewModel.poll()
        }
    }

    val overview = state.overview
    val orgs = overview?.organizations.orEmpty()
    val org = orgs.firstOrNull { it.slug == orgSlug }
    val orgId = org?.id
    val projects = overview?.projects.orEmpty().filter { orgId == null || it.organizationId == orgId }
    val projectIds = projects.map { it.id }.toSet()
    val apps = overview?.deployments.orEmpty().filter { it.project?.id in projectIds }
    val dbs = overview?.databases.orEmpty().filter { it.project?.id in projectIds }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (overview != null) {
                FloatingActionButtonMenu(
                    expanded = fabExpanded,
                    button = {
                        ToggleFloatingActionButton(
                            checked = fabExpanded,
                            onCheckedChange = { fabExpanded = it },
                        ) {
                            val icon = if (checkedProgress > 0.5f) Icons.Outlined.Close else Icons.Outlined.Add
                            Icon(
                                painter = rememberVectorPainter(icon),
                                contentDescription = if (fabExpanded) "Close" else "Create",
                                modifier = Modifier.animateIcon({ checkedProgress }),
                            )
                        }
                    },
                ) {
                    FloatingActionButtonMenuItem(
                        onClick = {
                            fabExpanded = false
                            when (projects.size) {
                                0 -> onCreateProject()
                                1 -> onDeployNew(projects.first().id)
                                else -> pickProjectForDeploy = true
                            }
                        },
                        icon = { Icon(Icons.Outlined.RocketLaunch, null) },
                        text = { Text("Deploy an app") },
                    )
                    FloatingActionButtonMenuItem(
                        onClick = { fabExpanded = false; onCreateProject() },
                        icon = { Icon(Icons.Outlined.CreateNewFolder, null) },
                        text = { Text("New project") },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> LoadingState(Modifier.fillMaxSize().statusBarsPadding(), "Loading your apps")
                state.error != null -> ErrorState(state.error.orEmpty(), onRetry = viewModel::load, modifier = Modifier.fillMaxSize().statusBarsPadding())
                else -> PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = viewModel::pullRefresh,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    val q = query.trim().lowercase()
                    fun matches(vararg fields: String?) = q.isEmpty() || fields.any { it?.lowercase()?.contains(q) == true }
                    fun passes(status: String) = when (filter) {
                        HomeFilter.ALL -> true
                        HomeFilter.ISSUES -> statusKind(status) == StatusKind.FAILED
                        HomeFilter.BUILDING -> statusKind(status) == StatusKind.PROGRESS
                        HomeFilter.STOPPED -> statusKind(status) == StatusKind.STOPPED
                    }
                    val visibleApps = apps.filter {
                        passes(it.status) && matches(it.label, it.name, it.project?.name, it.githubRepo, it.image, *it.ingresses.map { i -> i.host }.toTypedArray())
                    }
                    val visibleDbs = dbs.filter { passes(it.status) && matches(it.name, it.dbName, it.project?.name) }
                    val filtering = q.isNotEmpty() || filter != HomeFilter.ALL

                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        item(key = "header") {
                            HomeHeader(
                                account = account,
                                orgs = orgs,
                                selected = org,
                                onSelectOrg = viewModel::selectOrg,
                            )
                        }
                        item(key = "summary") { HealthSummary(apps = apps, dbs = dbs, onFilter = { filter = it }) }
                        item(key = "search") {
                            SearchField(query, onChange = { query = it })
                        }
                        item(key = "filters") {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(HomeFilter.entries) { f ->
                                    FilterChip(
                                        selected = filter == f,
                                        onClick = { filter = f },
                                        label = { Text(f.label) },
                                        leadingIcon = if (f != HomeFilter.ALL) {
                                            {
                                                StatusDot(
                                                    when (f) {
                                                        HomeFilter.ISSUES -> "failed"
                                                        HomeFilter.BUILDING -> "pending"
                                                        else -> "stopped"
                                                    },
                                                    size = 8.dp,
                                                )
                                            }
                                        } else null,
                                        shape = CircleShape,
                                        colors = FilterChipDefaults.filterChipColors(),
                                    )
                                }
                            }
                        }

                        if (state.active.isNotEmpty() && !filtering) {
                            item(key = "building-h") { SectionHeader("Building now") }
                            items(state.active, key = { "b-" + it.id }) { b ->
                                ActiveBuildCard(b, onClick = { onOpenApp(b.id) })
                            }
                        }

                        if (projects.isEmpty()) {
                            item(key = "empty") {
                                EmptyState(
                                    icon = Icons.Outlined.FolderOpen,
                                    title = "No projects yet",
                                    subtitle = "A project holds your apps and databases.",
                                    actionLabel = "Create a project",
                                    onAction = onCreateProject,
                                )
                            }
                        } else if (filtering) {
                            item(key = "results-h") { SectionHeader("${visibleApps.size + visibleDbs.size} results") }
                            if (visibleApps.isEmpty() && visibleDbs.isEmpty()) {
                                item(key = "no-results") {
                                    EmptyState(Icons.Outlined.SearchOff, "Nothing matches", "Try another name, domain or repository.")
                                }
                            }
                            items(visibleApps, key = { "a-" + it.id }) { app ->
                                OrchardCard(onClick = { onOpenApp(app.id) }, contentPadding = 4.dp) {
                                    AppRow(app, showProject = true, onClick = { onOpenApp(app.id) })
                                }
                            }
                            items(visibleDbs, key = { "d-" + it.id }) { db ->
                                OrchardCard(onClick = { onOpenDatabase(db.id) }, contentPadding = 4.dp) {
                                    DatabaseRow(db, onClick = { onOpenDatabase(db.id) })
                                }
                            }
                        } else {
                            item(key = "projects-h") { SectionHeader("Projects") }
                            items(projects, key = { "p-" + it.id }) { project ->
                                ProjectCard(
                                    project = project,
                                    apps = apps.filter { it.project?.id == project.id },
                                    dbs = dbs.filter { it.project?.id == project.id },
                                    onOpenProject = { onOpenProject(project.id) },
                                    onOpenApp = onOpenApp,
                                    onOpenDatabase = onOpenDatabase,
                                    onDeployNew = { onDeployNew(project.id) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (pickProjectForDeploy) {
        ModalBottomSheet(onDismissRequest = { pickProjectForDeploy = false }) {
            Text(
                "Deploy into which project?",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            LazyColumn(contentPadding = PaddingValues(bottom = 32.dp)) {
                items(projects, key = { it.id }) { p ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pickProjectForDeploy = false; onDeployNew(p.id) }
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        EntityGlyph(p.name, size = 40.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${p.count?.deployments ?: 0} apps",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(
    account: Account?,
    orgs: List<Organization>,
    selected: Organization?,
    onSelectOrg: (String?) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val hour = remember { LocalTime.now().hour }
    val greeting = when (hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    val first = account?.displayName?.split(" ")?.firstOrNull() ?: account?.username
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 12.dp, bottom = 4.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                if (first != null) "$greeting, $first" else greeting,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Box {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer)
                        .clickable(enabled = orgs.size > 1) { menu = true }
                        .padding(start = 10.dp, end = if (orgs.size > 1) 6.dp else 12.dp, top = 5.dp, bottom = 5.dp),
                ) {
                    Icon(Icons.Outlined.Workspaces, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        selected?.name ?: if (orgs.size == 1) orgs.first().name else "All organizations",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                    if (orgs.size > 1) {
                        Icon(Icons.Outlined.ExpandMore, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("All organizations") }, onClick = { menu = false; onSelectOrg(null) })
                    HorizontalDivider()
                    orgs.forEach { o ->
                        DropdownMenuItem(text = { Text(o.name) }, onClick = { menu = false; onSelectOrg(o.slug) })
                    }
                }
            }
        }
        Avatar(account, size = 48)
    }
}

@Composable
fun Avatar(account: Account?, size: Int) {
    val label = account?.displayName ?: account?.username ?: "?"
    Box(
        Modifier
            .size(size.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.tertiaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(initials(label), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
        if (!account?.avatarUrl.isNullOrBlank()) {
            AsyncImage(model = account?.avatarUrl, contentDescription = null, modifier = Modifier.fillMaxSize().clip(CircleShape))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun HealthSummary(apps: List<DeploymentSummary>, dbs: List<DatabaseSummary>, onFilter: (HomeFilter) -> Unit) {
    val kinds = apps.map { statusKind(it.status) } + dbs.map { statusKind(it.status) }
    val failing = kinds.count { it == StatusKind.FAILED }
    val progress = kinds.count { it == StatusKind.PROGRESS }
    val stopped = kinds.count { it == StatusKind.STOPPED }
    val healthy = kinds.count { it == StatusKind.HEALTHY }
    val s = OrchardTokens.status
    val (headline, tone, toneOn) = when {
        apps.isEmpty() && dbs.isEmpty() -> Triple("Nothing deployed yet", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
        failing > 0 -> Triple(
            if (failing == 1) "1 thing needs attention" else "$failing things need attention",
            s.failedContainer, s.failed,
        )
        progress > 0 -> Triple(
            if (progress == 1) "1 deploy in progress" else "$progress deploys in progress",
            s.progressContainer, s.progress,
        )
        else -> Triple("Everything is running", s.healthyContainer, s.healthy)
    }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(32.dp))
            .background(tone)
            .animateContentSize(),
    ) {
        Box(
            Modifier
                .size(150.dp)
                .align(Alignment.TopEnd)
                .offset(x = 36.dp, y = (-36).dp)
                .rotate(18f)
                .clip(MaterialShapes.Cookie12Sided.toShape())
                .background(toneOn.copy(alpha = 0.10f)),
        )
        Column(Modifier.padding(22.dp)) {
            Text(headline, style = MaterialTheme.typography.headlineSmall, color = toneOn)
            Spacer(Modifier.height(4.dp))
            Text(
                "${apps.size} apps · ${dbs.size} databases",
                style = MaterialTheme.typography.bodyMedium,
                color = toneOn.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Counter(healthy, "Running", "running", Modifier.weight(1f)) { onFilter(HomeFilter.ALL) }
                Counter(progress, "Working", "pending", Modifier.weight(1f)) { onFilter(HomeFilter.BUILDING) }
                Counter(failing, "Failing", "failed", Modifier.weight(1f)) { onFilter(HomeFilter.ISSUES) }
                Counter(stopped, "Stopped", "stopped", Modifier.weight(1f)) { onFilter(HomeFilter.STOPPED) }
            }
        }
    }
}

@Composable
private fun Counter(count: Int, label: String, status: String, modifier: Modifier, onClick: () -> Unit) {
    val palette = statusPalette(statusKind(status))
    Column(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Text("$count", style = MaterialTheme.typography.titleLarge, color = if (count > 0) palette.fg else MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(status, size = 6.dp)
            Spacer(Modifier.width(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        singleLine = true,
        placeholder = { Text("Search apps, domains, repos") },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        trailingIcon = if (query.isNotEmpty()) {
            { IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Close, "Clear") } }
        } else null,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun ActiveBuildCard(b: ActiveBuild, onClick: () -> Unit) {
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(b.id) { while (true) { kotlinx.coroutines.delay(1000); tick++ } }
    OrchardCard(onClick = onClick, containerColor = OrchardTokens.status.progressContainer.copy(alpha = 0.55f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EntityGlyph(b.label, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(b.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(b.project?.name, b.buildStep?.let { statusLabel(it) }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val elapsed = remember(tick) { durationBetween(b.buildStartedAt ?: b.updatedAt, null) ?: "" }
            Text(elapsed, style = MaterialTheme.typography.labelLarge, color = OrchardTokens.status.progress)
        }
        BuildProgress()
    }
}

@Composable
private fun ProjectCard(
    project: Project,
    apps: List<DeploymentSummary>,
    dbs: List<DatabaseSummary>,
    onOpenProject: () -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenDatabase: (String) -> Unit,
    onDeployNew: () -> Unit,
) {
    OrchardCard(contentPadding = 6.dp) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onOpenProject)
                .padding(12.dp),
        ) {
            EntityGlyph(project.name, size = 44.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val failing = apps.count { statusKind(it.status) == StatusKind.FAILED } + dbs.count { statusKind(it.status) == StatusKind.FAILED }
                Text(
                    buildString {
                        append("${apps.size} apps")
                        if (dbs.isNotEmpty()) append(" · ${dbs.size} databases")
                        if (failing > 0) append(" · $failing failing")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (failing > 0) OrchardTokens.status.failed else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Open project", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (apps.isEmpty() && dbs.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onDeployNew)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(14.dp),
            ) {
                Icon(Icons.Outlined.RocketLaunch, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text("Deploy the first app", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
        apps.forEach { AppRow(it, showProject = false, onClick = { onOpenApp(it.id) }) }
        dbs.forEach { DatabaseRow(it, onClick = { onOpenDatabase(it.id) }) }
    }
}

@Composable
fun AppRow(app: DeploymentSummary, showProject: Boolean, onClick: () -> Unit) {
    val kind = statusKind(app.status)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            if (!app.faviconUrl.isNullOrBlank()) {
                AsyncImage(app.faviconUrl, null, Modifier.size(20.dp))
            } else {
                Icon(Icons.Outlined.Apps, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                if (showProject) app.project?.name else null,
                app.ingresses.firstOrNull()?.host ?: ink.blavingad.orchard.ui.repoShortName(app.githubRepo) ?: app.image,
            ).joinToString(" · ")
            if (sub.isNotBlank()) {
                Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(8.dp))
        StatusDot(app.status)
        Spacer(Modifier.width(6.dp))
        Text(
            statusLabel(app.status),
            style = MaterialTheme.typography.labelMedium,
            color = if (kind == StatusKind.HEALTHY) MaterialTheme.colorScheme.onSurfaceVariant else statusPalette(kind).fg,
        )
    }
}

@Composable
fun DatabaseRow(db: DatabaseSummary, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.tertiaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.Storage, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(db.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                "Postgres" + (db.dbName?.let { " · $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatusDot(db.status)
        Spacer(Modifier.width(6.dp))
        Text(statusLabel(db.status), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
