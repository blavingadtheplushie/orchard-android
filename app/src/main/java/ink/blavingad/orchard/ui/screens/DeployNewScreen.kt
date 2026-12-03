package ink.blavingad.orchard.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.CreateDeploymentRequest
import ink.blavingad.orchard.data.model.CreateFromGithubRequest
import ink.blavingad.orchard.data.model.EnvInput
import ink.blavingad.orchard.data.model.GithubBranch
import ink.blavingad.orchard.data.model.GithubRepo
import ink.blavingad.orchard.data.model.GithubStatus
import ink.blavingad.orchard.data.model.PortSpec
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.EnvEditor
import ink.blavingad.orchard.ui.EnvRow
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.relativeTime
import ink.blavingad.orchard.ui.screens.app.CardTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeployNewUi(
    val github: GithubStatus? = null,
    val githubError: String? = null,
    val repos: List<GithubRepo>? = null,
    val reposLoading: Boolean = false,
    val branches: List<GithubBranch> = emptyList(),
    val projectName: String? = null,
)

@HiltViewModel
class DeployNewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    private val projectId: String = checkNotNull(savedStateHandle["projectId"])
    private val _state = MutableStateFlow(DeployNewUi())
    val state: StateFlow<DeployNewUi> = _state
    var webBase: String? = null
        private set

    init {
        viewModelScope.launch {
            val session = runCatching { apiFactory.session() }.getOrNull() ?: return@launch
            webBase = session.webBase
            runCatching { session.api.project(projectId).name }.onSuccess { _state.value = _state.value.copy(projectName = it) }
            runCatching { session.api.githubStatus() }
                .onSuccess {
                    _state.value = _state.value.copy(github = it)
                    if (it.linked && !it.tokenExpired) loadRepos()
                }
                .onFailure { _state.value = _state.value.copy(githubError = it.friendly()) }
        }
    }

    fun loadRepos() {
        _state.value = _state.value.copy(reposLoading = true)
        viewModelScope.launch {
            runCatching { apiFactory.api().githubRepos().repositories }
                .onSuccess { _state.value = _state.value.copy(repos = it.sortedByDescending { r -> r.pushedAt }, reposLoading = false) }
                .onFailure { _state.value = _state.value.copy(reposLoading = false, githubError = it.friendly()) }
        }
    }

    fun loadBranches(fullName: String) {
        _state.value = _state.value.copy(branches = emptyList())
        val (owner, repo) = fullName.split('/', limit = 2).takeIf { it.size == 2 } ?: return
        viewModelScope.launch {
            runCatching { apiFactory.api().githubBranches(owner, repo) }
                .onSuccess { _state.value = _state.value.copy(branches = it) }
        }
    }

    fun deployGit(
        name: String, repoUrl: String, branch: String, buildType: String?, dockerfile: String, rootDir: String,
        port: Int?, replicas: Int, env: List<EnvInput>, publicUrl: Boolean, onDone: (String) -> Unit,
    ) {
        var id: String? = null
        action("deploy", "Deploying ${name.trim()}", after = { id?.let(onDone) }) {
            id = apiFactory.api().createDeploymentFromGithub(
                projectId,
                CreateFromGithubRequest(
                    name = name.trim(),
                    repoUrl = repoUrl.trim(),
                    branch = branch.trim().ifBlank { null },
                    buildType = buildType,
                    dockerfilePath = dockerfile.trim().ifBlank { null }.takeIf { buildType != "railpack" },
                    rootDirectory = rootDir.trim().ifBlank { null },
                    ports = ports(port),
                    replicas = replicas,
                    env = env,
                    autoUrl = publicUrl && port != null,
                ),
            ).id
        }
    }

    fun deployImage(
        name: String, image: String, startCommand: String, port: Int?, replicas: Int,
        env: List<EnvInput>, publicUrl: Boolean, onDone: (String) -> Unit,
    ) {
        var id: String? = null
        action("deploy", "Deploying ${name.trim()}", after = { id?.let(onDone) }) {
            id = apiFactory.api().createDeployment(
                projectId,
                CreateDeploymentRequest(
                    name = name.trim(),
                    image = image.trim(),
                    ports = ports(port),
                    replicas = replicas,
                    env = env,
                    autoUrl = publicUrl && port != null,
                    startCommand = startCommand.trim().ifBlank { null },
                ),
            ).id
        }
    }

    private fun ports(port: Int?) = port?.let { listOf(PortSpec("http", it, it)) } ?: emptyList()
}

private enum class Source { GITHUB, IMAGE }
private val BUILD_TYPES = listOf(null to "Auto-detect", "railpack" to "Railpack", "dockerfile" to "Dockerfile")
private val NAME_RE = Regex("[a-z0-9]([a-z0-9-]{0,48}[a-z0-9])?")

private fun slugify(s: String) = s.lowercase().replace(Regex("[^a-z0-9-]+"), "-").trim('-').take(50)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun DeployNewScreen(
    onDeployed: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: DeployNewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    val uri = LocalUriHandler.current

    var source by rememberSaveable { mutableStateOf(Source.GITHUB) }
    var name by rememberSaveable { mutableStateOf("") }
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var repoUrl by rememberSaveable { mutableStateOf("") }
    var selectedRepo by rememberSaveable { mutableStateOf<String?>(null) }
    var branch by rememberSaveable { mutableStateOf("") }
    var buildType by rememberSaveable { mutableStateOf<String?>(null) }
    var dockerfile by rememberSaveable { mutableStateOf("Dockerfile") }
    var rootDir by rememberSaveable { mutableStateOf("") }
    var image by rememberSaveable { mutableStateOf("") }
    var startCommand by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf("80") }
    var publicUrl by rememberSaveable { mutableStateOf(true) }
    var replicas by rememberSaveable { mutableIntStateOf(1) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    var pickRepo by remember { mutableStateOf(false) }
    val env = remember { mutableStateListOf<EnvRow>() }

    val linked = state.github?.linked == true && state.github?.tokenExpired != true
    val portInt = port.toIntOrNull()?.takeIf { it in 1..65535 }
    val nameOk = name.matches(NAME_RE)
    val sourceOk = when (source) {
        Source.GITHUB -> repoUrl.isNotBlank()
        Source.IMAGE -> image.isNotBlank()
    }

    fun chooseRepo(r: GithubRepo) {
        selectedRepo = r.fullName
        repoUrl = "https://github.com/${r.fullName}"
        branch = r.defaultBranch ?: "main"
        if (!nameTouched) name = slugify(r.fullName.substringAfter('/'))
        viewModel.loadBranches(r.fullName)
    }

    FormScaffold(
        title = state.projectName?.let { "Deploy to $it" } ?: "Deploy an app",
        onCancel = onCancel,
        snackbar = snackbar,
        busy = busy != null,
        submitLabel = "Deploy",
        submitEnabled = nameOk && sourceOk && (port.isBlank() || portInt != null),
        onSubmit = {
            val envInputs = env.filter { it.key.isNotBlank() }.map { EnvInput(it.key.trim(), it.value, it.secret) }
            when (source) {
                Source.GITHUB -> viewModel.deployGit(name, repoUrl, branch, buildType, dockerfile, rootDir, portInt, replicas, envInputs, publicUrl, onDeployed)
                Source.IMAGE -> viewModel.deployImage(name, image, startCommand, portInt, replicas, envInputs, publicUrl, onDeployed)
            }
        },
    ) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Source.entries.forEachIndexed { i, s ->
                SegmentedButton(
                    selected = source == s,
                    onClick = { source = s },
                    shape = SegmentedButtonDefaults.itemShape(i, Source.entries.size),
                    icon = { Icon(if (s == Source.GITHUB) Icons.Outlined.Code else Icons.Outlined.Inventory2, null, Modifier.size(18.dp)) },
                ) { Text(if (s == Source.GITHUB) "Git repository" else "Container image") }
            }
        }

        AnimatedContent(source, label = "source") { s ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (s) {
                    Source.GITHUB -> {
                        if (linked) {
                            OrchardCard(onClick = { pickRepo = true }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.FolderOpen, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(selectedRepo ?: "Choose a repository", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "From @${state.github?.username ?: "GitHub"}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Icon(Icons.Outlined.UnfoldMore, null)
                                }
                            }
                        } else if (state.github != null) {
                            OrchardCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    if (state.github?.tokenExpired == true) "Your GitHub link expired." else "GitHub isn't linked to your account.",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    "Public repositories work with a URL. Link GitHub on the web to pick private ones and deploy on push.",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                viewModel.webBase?.let { base ->
                                    TextButton(onClick = { runCatching { uri.openUri("$base/user/settings") } }) { Text("Link GitHub on the web") }
                                }
                            }
                        }
                        OutlinedTextField(
                            value = repoUrl,
                            onValueChange = {
                                repoUrl = it.trim(); selectedRepo = null
                                if (!nameTouched) name = slugify(it.trimEnd('/').substringAfterLast('/').removeSuffix(".git"))
                            },
                            label = { Text("Repository URL") },
                            placeholder = { Text("https://github.com/you/app") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state.branches.isNotEmpty()) {
                            Text("Branch", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.branches.take(12).forEach { b ->
                                    FilterChip(selected = branch == b.name, onClick = { branch = b.name }, label = { Text(b.name) })
                                }
                            }
                        } else {
                            OutlinedTextField(
                                value = branch,
                                onValueChange = { branch = it.trim() },
                                label = { Text("Branch") },
                                placeholder = { Text("Default branch") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Text("Build with", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BUILD_TYPES.forEach { (value, label) ->
                                FilterChip(selected = buildType == value, onClick = { buildType = value }, label = { Text(label) })
                            }
                        }
                        Text(
                            when (buildType) {
                                "railpack" -> "Detects the language and builds without a Dockerfile."
                                "dockerfile" -> "Builds the Dockerfile in your repository."
                                else -> "Uses your Dockerfile if there is one, Railpack otherwise."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Source.IMAGE -> {
                        OutlinedTextField(
                            value = image,
                            onValueChange = {
                                image = it.trim()
                                if (!nameTouched) name = slugify(it.substringAfterLast('/').substringBefore(':').substringBefore('@'))
                            },
                            label = { Text("Image") },
                            placeholder = { Text("ghcr.io/you/app:latest") },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it.lowercase().replace(' ', '-'); nameTouched = true },
            label = { Text("App name") },
            singleLine = true,
            isError = name.isNotEmpty() && !nameOk,
            supportingText = { Text("Lowercase letters, digits and dashes. Used in the default URL.") },
            modifier = Modifier.fillMaxWidth(),
        )

        OrchardCard {
            CardTitle("Networking", Icons.Outlined.Public)
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter(Char::isDigit).take(5) },
                label = { Text("Port the app listens on") },
                singleLine = true,
                isError = port.isNotBlank() && portInt == null,
                supportingText = { Text("Leave empty for a worker with no HTTP traffic.") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Public URL", style = MaterialTheme.typography.bodyLarge)
                    Text("Give it an HTTPS address on the internet", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = publicUrl && portInt != null, onCheckedChange = { publicUrl = it }, enabled = portInt != null)
            }
        }

        OrchardCard {
            CardTitle("Environment", Icons.Outlined.DataObject, trailing = env.size.takeIf { it > 0 }?.toString())
            EnvEditor(env)
        }

        TextButton(onClick = { advanced = !advanced }) {
            Icon(if (advanced) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, null)
            Spacer(Modifier.width(6.dp))
            Text("Advanced")
        }
        if (advanced) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Replicas", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                FilledTonalIconButton(onClick = { if (replicas > 1) replicas-- }, enabled = replicas > 1) { Icon(Icons.Outlined.Remove, "Fewer") }
                Text("$replicas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 16.dp))
                FilledTonalIconButton(onClick = { if (replicas < 10) replicas++ }) { Icon(Icons.Outlined.Add, "More") }
            }
            if (source == Source.GITHUB) {
                OutlinedTextField(rootDir, { rootDir = it.trim() }, label = { Text("Root directory") }, placeholder = { Text("/") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (buildType != "railpack") {
                    OutlinedTextField(dockerfile, { dockerfile = it.trim() }, label = { Text("Dockerfile path") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            } else {
                OutlinedTextField(startCommand, { startCommand = it }, label = { Text("Start command (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (pickRepo) {
        var q by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { pickRepo = false }) {
            Column(Modifier.padding(horizontal = 16.dp)) {
                OutlinedTextField(
                    value = q,
                    onValueChange = { q = it },
                    placeholder = { Text("Search repositories") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                when {
                    state.reposLoading -> LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 16.dp))
                    state.repos == null -> TextButton(onClick = viewModel::loadRepos) { Text("Load repositories") }
                }
                val list = state.repos.orEmpty().filter { q.isBlank() || it.fullName.contains(q, ignoreCase = true) }
                LazyColumn(Modifier.heightIn(max = 520.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(list, key = { it.id.toString() + it.fullName }) { r ->
                        ListItem(
                            headlineContent = { Text(r.fullName.substringAfter('/'), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            supportingContent = {
                                Text(
                                    listOfNotNull(r.fullName.substringBefore('/'), r.defaultBranch, r.pushedAt?.let { "pushed ${relativeTime(it)}" })
                                        .joinToString(" · "),
                                    maxLines = 1,
                                )
                            },
                            leadingContent = { Icon(if (r.private) Icons.Outlined.Lock else Icons.Outlined.Public, null) },
                            modifier = Modifier.clickableRow { chooseRepo(r); pickRepo = false },
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit) = this.clickable(onClick = onClick)
