package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.RenameRequest
import ink.blavingad.orchard.data.model.TemplateDetail
import ink.blavingad.orchard.data.model.TemplateInstance
import ink.blavingad.orchard.data.model.TemplateParameter
import ink.blavingad.orchard.data.model.TemplateSummary
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.EntityGlyph
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.StatusBadge
import ink.blavingad.orchard.ui.StatusDot
import ink.blavingad.orchard.ui.Tag
import ink.blavingad.orchard.ui.screens.app.CardTitle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import retrofit2.HttpException
import javax.inject.Inject

// =========================================================== template catalog

data class TemplatesUi(
    val loading: Boolean = true,
    val error: String? = null,
    val templates: List<TemplateSummary> = emptyList(),
)

@HiltViewModel
class TemplatesViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    val projectId: String = checkNotNull(savedStateHandle["projectId"])

    private val _state = MutableStateFlow(TemplatesUi())
    val state: StateFlow<TemplatesUi> = _state

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            runCatching { apiFactory.api().templates() }
                .onSuccess { _state.value = TemplatesUi(loading = false, templates = it) }
                .onFailure { _state.value = _state.value.copy(loading = false, error = it.friendly()) }
        }
    }
}

private fun categoryLabel(c: String?): String = when (c) {
    null, "" -> "Other"
    "ai" -> "AI"
    "cms" -> "CMS"
    else -> c.replaceFirstChar { it.uppercase() }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun TemplatesScreen(
    onBack: () -> Unit,
    onOpenTemplate: (String) -> Unit,
    viewModel: TemplatesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var search by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }

    val categories = state.templates.mapNotNull { it.category }.distinct().sorted()
    val filtered = state.templates.filter { t ->
        (category == null || t.category == category) &&
            (search.isBlank() ||
                t.displayName.contains(search, ignoreCase = true) ||
                t.description?.contains(search, ignoreCase = true) == true ||
                t.tags.any { it.contains(search, ignoreCase = true) })
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text("Templates") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> LoadingState(label = "Loading templates")
                state.error != null -> ErrorState(state.error.orEmpty(), onRetry = viewModel::load)
                else -> Column(Modifier.fillMaxSize()) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Search templates") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    )
                    if (categories.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            FilterChip(
                                selected = category == null,
                                onClick = { category = null },
                                label = { Text("All") },
                            )
                            categories.forEach { c ->
                                FilterChip(
                                    selected = category == c,
                                    onClick = { category = if (category == c) null else c },
                                    label = { Text(categoryLabel(c)) },
                                )
                            }
                        }
                    }
                    if (filtered.isEmpty()) {
                        EmptyState(
                            Icons.Outlined.Extension,
                            "No templates",
                            "Nothing matches this search.",
                        )
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(160.dp),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            items(filtered, key = { it.id }) { t ->
                                TemplateTile(t) { onOpenTemplate(t.id) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplateTile(t: TemplateSummary, onClick: () -> Unit) {
    OrchardCard(onClick = onClick, contentPadding = 16.dp, shape = RoundedCornerShape(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TemplateIcon(t.icon, t.displayName, size = 40.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(t.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                t.category?.let { Text(categoryLabel(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (!t.description.isNullOrBlank()) {
            Text(t.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Template icons are either an https URL or a lucide-style name; fall back to a glyph. */
@Composable
fun TemplateIcon(icon: String?, name: String, size: androidx.compose.ui.unit.Dp = 36.dp) {
    if (!icon.isNullOrBlank() && icon.startsWith("http")) {
        Box(
            Modifier.size(size).clip(RoundedCornerShape(size / 3)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(icon, null, Modifier.size(size * 0.62f))
        }
    } else {
        EntityGlyph(name, size = size)
    }
}

// =========================================================== template detail + deploy

data class TemplateDeployUi(
    val loading: Boolean = true,
    val error: String? = null,
    val template: TemplateDetail? = null,
    val projectName: String? = null,
)

@HiltViewModel
class TemplateDeployViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    val projectId: String = checkNotNull(savedStateHandle["projectId"])
    val templateId: String = checkNotNull(savedStateHandle["templateId"])

    private val _state = MutableStateFlow(TemplateDeployUi())
    val state: StateFlow<TemplateDeployUi> = _state

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val api = apiFactory.api()
                val tpl = api.template(templateId)
                val name = runCatching { api.project(projectId).name }.getOrNull()
                _state.value = TemplateDeployUi(loading = false, template = tpl, projectName = name)
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.friendly())
            }
        }
    }

    fun deploy(values: Map<String, String>, onDeployed: (String) -> Unit) {
        val tpl = _state.value.template ?: return
        var instanceId: String? = null
        action("deploy", "Deploying ${tpl.displayName}", after = { instanceId?.let(onDeployed) }) {
            instanceId = apiFactory.api().deployTemplate(
                projectId,
                ink.blavingad.orchard.data.model.DeployTemplateRequest(
                    templateId = tpl.id,
                    parameters = buildJsonObject {
                        values.forEach { (k, v) -> put(k, JsonPrimitive(v)) }
                    },
                ),
            ).id
        }
    }
}

/** Same ordering as the web: plain settings first, then secrets. */
private val PARAM_ORDER = mapOf("string" to 0, "select" to 1, "number" to 2, "boolean" to 3, "secret" to 4)

private fun isDomainParam(p: TemplateParameter): Boolean {
    if (p.type != "string") return false
    return p.name.split(Regex("(?=[A-Z])|[_\\s-]")).any { it.lowercase() in setOf("domain", "host", "hostname") }
}

private fun isNameParam(p: TemplateParameter): Boolean {
    if (p.type != "string" || isDomainParam(p)) return false
    return p.name.split(Regex("(?=[A-Z])|[_\\s-]")).any { it.lowercase() == "name" }
}

private fun slugify(s: String): String =
    s.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-').take(60)

/** Client-side mirror of the server's validation, so the form can react live. */
fun paramProblem(p: TemplateParameter, value: String): String? {
    val empty = value.isBlank()
    if (empty) return if (p.required) "${p.displayName} is required" else null
    when (p.type) {
        "number" -> {
            val n = value.toDoubleOrNull() ?: return "Enter a number"
            p.validation?.min?.let { if (n < it) return "At least ${fmtNum(it)}" }
            p.validation?.max?.let { if (n > it) return "At most ${fmtNum(it)}" }
        }
        "string" -> {
            val pattern = p.validation?.pattern ?: return null
            if (!Regex(pattern).matches(value)) {
                val slug = if (isNameParam(p)) slugify(value) else ""
                if (slug.isEmpty() || !Regex(pattern).matches(slug)) {
                    return p.validation?.message ?: "This value isn't valid"
                }
            }
        }
        "secret" -> {
            p.validation?.min?.let { if (value.length < it.toInt()) return "At least ${it.toInt()} characters" }
            p.validation?.max?.let { if (value.length > it.toInt()) return "At most ${it.toInt()} characters" }
        }
    }
    return null
}

private fun fmtNum(n: Double): String = if (n == n.toLong().toDouble()) n.toLong().toString() else n.toString()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun TemplateDeployScreen(
    onDeployed: (String) -> Unit,
    onCancel: () -> Unit,
    viewModel: TemplateDeployViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)

    val tpl = state.template
    // Values keyed by parameter name; booleans are stored as "true"/"false".
    val values = remember(tpl?.id) { mutableStateMapOf<String, String>() }
    var touched by remember(tpl?.id) { mutableStateOf(false) }
    var showSecrets by rememberSaveable { mutableStateOf(false) }

    // Seed defaults once the template is loaded.
    LaunchedEffect(tpl?.id) {
        val t = tpl ?: return@LaunchedEffect
        t.parameters.forEach { p ->
            if (!values.containsKey(p.name)) {
                values[p.name] = when (val d = p.default) {
                    is JsonPrimitive -> d.content
                    else -> if (p.type == "boolean") "false" else ""
                }
            }
        }
    }

    val settings = tpl?.parameters?.filter { it.type != "secret" }?.sortedBy { PARAM_ORDER[it.type] ?: 9 }.orEmpty()
    val secrets = tpl?.parameters?.filter { it.type == "secret" }.orEmpty()
    val problems = settings.mapNotNull { p -> paramProblem(p, values[p.name].orEmpty())?.let { p.displayName to it } }
    val blocked = problems.isNotEmpty()

    fun submit() {
        touched = true
        if (blocked || busy != null) return
        viewModel.deploy(values.toMap(), onDeployed)
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(tpl?.displayName ?: "Deploy template", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
            )
        },
        bottomBar = {
            androidx.compose.material3.Surface(tonalElevation = 3.dp) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                    Button(
                        onClick = ::submit,
                        enabled = !blocked && busy == null,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) {
                        if (busy != null) androidx.compose.material3.LoadingIndicator(Modifier.size(28.dp), color = MaterialTheme.colorScheme.onPrimary)
                        else Text("Deploy ${tpl?.displayName ?: "template"}", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> LoadingState(label = "Loading template")
                state.error != null -> ErrorState(state.error.orEmpty(), onRetry = viewModel::load)
                tpl != null -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TemplateIcon(tpl.icon, tpl.displayName, size = 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(tpl.displayName, style = MaterialTheme.typography.headlineSmall)
                            Row {
                                tpl.category?.let { Tag(categoryLabel(it)) }
                                Spacer(Modifier.width(6.dp))
                                tpl.version?.let { Tag("v$it") }
                            }
                        }
                    }
                    if (!tpl.description.isNullOrBlank()) {
                        Text(tpl.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (touched && problems.isNotEmpty()) {
                        androidx.compose.material3.Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    problems.forEach { (name, msg) ->
                                        Text("$name: $msg", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                }
                            }
                        }
                    }

                    // What gets created
                    OrchardCard {
                        CardTitle("What gets created", Icons.Outlined.Extension)
                        tpl.resources.forEach { r ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    when (r.type) {
                                        "database" -> Icons.Outlined.Storage
                                        "ingress" -> Icons.Outlined.Language
                                        else -> Icons.Outlined.Extension
                                    },
                                    null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(r.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Tag(r.type)
                            }
                        }
                    }

                    // Settings
                    if (settings.isNotEmpty()) {
                        Text("Configure", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        settings.forEach { p -> ParamField(p, values, showError = touched) }
                    }

                    // Secrets
                    if (secrets.isNotEmpty()) {
                        Text("Secrets", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        Text(
                            "Leave them empty and Orchard generates strong values on deploy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        secrets.forEach { p -> ParamField(p, values, showError = touched, secret = true) }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ParamField(
    p: TemplateParameter,
    values: kotlin.collections.MutableMap<String, String>,
    showError: Boolean,
    secret: Boolean = false,
) {
    val value = values[p.name].orEmpty()
    val problem = if (showError) paramProblem(p, value) else null
    val suggestion = if (isDomainParam(p)) {
        val appName = values.entries.firstOrNull { isNameParamByName(it.key) }?.value
        appName?.takeIf { it.isNotBlank() }?.let { slugify(it) + ".orc.notri1.fr" }
    } else null

    when (p.type) {
        "boolean" -> Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.displayName, style = MaterialTheme.typography.bodyLarge)
                p.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Switch(
                checked = value == "true",
                onCheckedChange = { values[p.name] = if (it) "true" else "false" },
            )
        }
        "select" -> Column {
            Text(p.displayName, style = MaterialTheme.typography.bodyLarge)
            p.description?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                p.options.forEach { o ->
                    FilterChip(
                        selected = value == o.value,
                        onClick = { values[p.name] = o.value },
                        label = { Text(o.label ?: o.value) },
                    )
                }
            }
        }
        else -> Column {
            var visible by remember(p.name) { mutableStateOf(!secret) }
            OutlinedTextField(
                value = value,
                onValueChange = { raw ->
                    var v = raw
                    if (p.type == "number") v = v.filter { it.isDigit() || it == '.' }
                    values[p.name] = v
                },
                label = { Text(p.displayName) },
                placeholder = {
                    Text(
                        if (secret) (p.placeholder ?: "Generated on deploy")
                        else (suggestion ?: p.placeholder ?: ""),
                    )
                },
                supportingText = {
                    val text = problem ?: p.description
                    if (text != null) Text(text)
                },
                isError = problem != null,
                singleLine = true,
                visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(
                    keyboardType = when {
                        p.type == "number" -> KeyboardType.Number
                        secret -> KeyboardType.Password
                        else -> KeyboardType.Text
                    },
                ),
                trailingIcon = if (secret) {
                    {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (visible) "Hide" else "Show")
                        }
                    }
                } else null,
                textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = if (secret) FontFamily.Monospace else FontFamily.Default),
                modifier = Modifier.fillMaxWidth(),
            )
            if (secret) {
                Text(
                    "Leave empty to auto-generate",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun isNameParamByName(name: String): Boolean {
    return name.split(Regex("(?=[A-Z])|[_\\s-]")).any { it.lowercase() == "name" } &&
        name.split(Regex("(?=[A-Z])|[_\\s-]")).none { it.lowercase() in setOf("domain", "host", "hostname") }
}

// =========================================================== template instance

data class TemplateInstanceUi(
    val loading: Boolean = true,
    val error: String? = null,
    val instance: TemplateInstance? = null,
)

@HiltViewModel
class TemplateInstanceViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    val instanceId: String = checkNotNull(savedStateHandle["instanceId"])

    private val _state = MutableStateFlow(TemplateInstanceUi())
    val state: StateFlow<TemplateInstanceUi> = _state

    init { load() }

    fun load(quiet: Boolean = false) {
        if (!quiet) _state.value = _state.value.copy(loading = _state.value.instance == null, error = null)
        viewModelScope.launch {
            runCatching { apiFactory.api().templateInstance(instanceId) }
                .onSuccess { _state.value = TemplateInstanceUi(loading = false, instance = it) }
                .onFailure { if (!quiet || _state.value.instance == null) _state.value = _state.value.copy(loading = false, error = it.friendly()) }
        }
    }

    fun rename(name: String) = action("rename", "Renamed", { load(true) }) {
        apiFactory.api().renameTemplateInstance(instanceId, RenameRequest(name.trim()))
    }

    fun delete(onDone: () -> Unit) = action("delete", "Template deleted", onDone) {
        apiFactory.api().deleteTemplateInstance(instanceId).let { if (!it.isSuccessful) throw HttpException(it) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TemplateInstanceScreen(
    onBack: () -> Unit,
    onOpenApp: (String) -> Unit,
    onOpenDatabase: (String) -> Unit,
    viewModel: TemplateInstanceViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) { kotlinx.coroutines.delay(10_000); viewModel.load(quiet = true) }
    }

    val instance = state.instance
    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(instance?.name ?: "Template", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = {
                    if (busy != null) androidx.compose.material3.LoadingIndicator(Modifier.size(32.dp))
                    IconButton(onClick = { viewModel.load() }) { Icon(Icons.Outlined.Refresh, "Refresh") }
                    if (instance != null) Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Rename") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                onClick = { menu = false; renaming = true },
                            )
                            androidx.compose.material3.DropdownMenuItem(
                                text = { Text("Delete") },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                                onClick = { menu = false; deleting = true },
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> LoadingState(label = "Loading template")
                state.error != null && instance == null -> ErrorState(state.error.orEmpty(), onRetry = { viewModel.load() })
                instance != null -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TemplateIcon(instance.template?.icon, instance.template?.displayName ?: instance.name, size = 56.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(instance.name, style = MaterialTheme.typography.headlineSmall)
                            instance.template?.displayName?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        StatusBadge(instance.status)
                    }

                    // Apps
                    if (instance.deployments.isNotEmpty()) {
                        Text("Apps", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        instance.deployments.forEach { d ->
                            OrchardCard(onClick = { onOpenApp(d.id) }, contentPadding = 14.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TemplateIcon(d.icon, d.label, size = 36.dp)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(d.label, style = MaterialTheme.typography.bodyLarge)
                                        d.image?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    }
                                    StatusDot(d.status)
                                }
                            }
                        }
                    }

                    // Databases
                    if (instance.databases.isNotEmpty()) {
                        Text("Databases", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        instance.databases.forEach { db ->
                            OrchardCard(onClick = { onOpenDatabase(db.id) }, contentPadding = 14.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Storage, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(db.name, style = MaterialTheme.typography.bodyLarge)
                                        db.dbName?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                                    }
                                    StatusDot(db.status)
                                }
                            }
                        }
                    }

                    // URLs
                    if (instance.ingresses.isNotEmpty()) {
                        Text("URLs", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        instance.ingresses.forEach { ing ->
                            val url = ing.url ?: "https://" + ing.host
                            OrchardCard(onClick = { }, contentPadding = 14.dp) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Outlined.Language, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(ing.host, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(url, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Icon(Icons.Outlined.ArrowOutward, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    // Parameters (secrets shown as dots)
                    if (!instance.parameters.isNullOrEmpty()) {
                        Text("Parameters", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        OrchardCard {
                            val defs = instance.parameterDefs.associateBy { it.name }
                            val order = instance.parameterDefs.map { it.name }.filter { instance.parameters.containsKey(it) } +
                                instance.parameters.keys.filter { k -> defs[k] == null }
                            order.forEach { key ->
                                val def = defs[key]
                                val raw = instance.parameters[key]
                                val isSecret = def?.type == "secret" || raw is JsonNull || raw == null
                                val shown = when {
                                    raw == null -> "—"
                                    isSecret -> "••••••••"
                                    else -> raw.toString()
                                }
                                Row(Modifier.fillMaxWidth()) {
                                    Text(def?.displayName ?: key, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                                    Text(shown, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }

    if (renaming && instance != null) {
        var name by remember { mutableStateOf(instance.name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("Rename") },
            text = { OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { Button(enabled = name.isNotBlank(), onClick = { renaming = false; viewModel.rename(name) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
    if (deleting && instance != null) {
        ConfirmDialog(
            title = "Delete ${instance.name}?",
            text = "This deletes every app, database and URL the template created. It can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            requireText = instance.name,
            icon = Icons.Outlined.Delete,
            onConfirm = { deleting = false; viewModel.delete(onBack) },
            onDismiss = { deleting = false },
        )
    }
}
