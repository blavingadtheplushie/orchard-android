package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.OrchardJson
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.data.remote.sse
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.copyToClipboard
import ink.blavingad.orchard.ui.screens.app.StreamStatus
import ink.blavingad.orchard.ui.screens.app.stripAnsi
import ink.blavingad.orchard.ui.theme.OrchardTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import javax.inject.Inject

data class BuildLogUi(
    val text: String = "",
    val status: StreamStatus = StreamStatus.CONNECTING,
    val error: String? = null,
    val title: String = "Build log",
    val outcome: String? = null,
)

@HiltViewModel
class BuildLogViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {
    private val deploymentId: String = checkNotNull(savedStateHandle["deploymentId"])
    private val runId: String = checkNotNull(savedStateHandle["runId"])
    private val _state = MutableStateFlow(BuildLogUi())
    val state: StateFlow<BuildLogUi> = _state
    private var job: Job? = null

    init { load() }

    fun load() {
        job?.cancel()
        _state.value = BuildLogUi()
        job = viewModelScope.launch {
            val api = apiFactory.api()
            val name = runCatching { api.deployment(deploymentId).label }.getOrNull()
            if (name != null) _state.value = _state.value.copy(title = name)
            if (runId == "current") {
                streamCurrent()
                return@launch
            }
            // A finished run: one fetch. A live one: poll until it ends.
            try {
                while (true) {
                    val logs = api.buildRunLogs(deploymentId, runId)
                    _state.value = _state.value.copy(
                        text = stripAnsi(logs.logs.orEmpty()),
                        status = if (logs.live) StreamStatus.LIVE else StreamStatus.ENDED,
                    )
                    if (!logs.live) break
                    delay(3_000)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(status = StreamStatus.ERROR, error = e.friendly())
            }
        }
    }

    private suspend fun streamCurrent() {
        val sb = StringBuilder()
        try {
            val session = apiFactory.session()
            session.sse("observe/deployments/$deploymentId/build-logs/stream").collect { ev ->
                val obj = runCatching { OrchardJson.parseToJsonElement(ev.data) as? JsonObject }.getOrNull() ?: return@collect
                if ((obj["reset"] as? JsonPrimitive)?.booleanOrNull == true) sb.setLength(0)
                (obj["chunk"] as? JsonPrimitive)?.content?.let {
                    sb.append(stripAnsi(it))
                    _state.value = _state.value.copy(text = sb.toString(), status = StreamStatus.LIVE)
                }
                if ((obj["done"] as? JsonPrimitive)?.booleanOrNull == true) {
                    _state.value = _state.value.copy(
                        status = StreamStatus.ENDED,
                        outcome = (obj["status"] as? JsonPrimitive)?.content,
                    )
                }
            }
            if (_state.value.status != StreamStatus.ENDED) _state.value = _state.value.copy(status = StreamStatus.ENDED)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { apiFactory.api().currentBuildLogs(deploymentId) }
                .onSuccess {
                    _state.value = _state.value.copy(
                        text = stripAnsi(it.logs.orEmpty()).ifBlank { it.buildError.orEmpty() },
                        status = StreamStatus.ENDED,
                        outcome = it.status,
                    )
                }
                .onFailure { _state.value = _state.value.copy(status = StreamStatus.ERROR, error = it.friendly()) }
        }
    }
}

private val ERROR_LINE = Regex("(?i)\\b(error|failed|fatal|exception)\\b")
private val STEP_LINE = Regex("^(#\\d+ |Step \\d+|==> |\\[\\d+/\\d+])")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BuildLogScreen(onBack: () -> Unit, viewModel: BuildLogViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var wrap by remember { mutableStateOf(true) }
    var follow by remember { mutableStateOf(true) }
    val lines = remember(state.text) { state.text.lines() }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size, follow) {
        if (follow && lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(state.title, maxLines = 1)
                        Text(
                            when (state.status) {
                                StreamStatus.LIVE -> "Live"
                                StreamStatus.CONNECTING -> "Connecting…"
                                StreamStatus.ENDED -> state.outcome?.let { "Finished · $it" } ?: "Finished"
                                StreamStatus.ERROR -> "Unavailable"
                                StreamStatus.IDLE -> ""
                            } + " · ${lines.size} lines",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (state.status == StreamStatus.LIVE) OrchardTokens.status.progress else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") } },
                actions = {
                    IconToggleButton(checked = wrap, onCheckedChange = { wrap = it }) { Icon(Icons.AutoMirrored.Outlined.WrapText, "Wrap lines") }
                    IconButton(onClick = { copyToClipboard(context, "Build log", state.text) }, enabled = state.text.isNotEmpty()) {
                        Icon(Icons.Outlined.ContentCopy, "Copy")
                    }
                    IconButton(onClick = viewModel::load) { Icon(Icons.Outlined.Refresh, "Reload") }
                },
            )
        },
        floatingActionButton = {
            if (!follow && lines.isNotEmpty()) {
                SmallFloatingActionButton(onClick = { follow = true }) { Icon(Icons.Outlined.VerticalAlignBottom, "Jump to end") }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.status == StreamStatus.ERROR && state.text.isEmpty() ->
                    ErrorState(state.error ?: "Couldn't load the log", onRetry = viewModel::load)
                state.text.isEmpty() && state.status != StreamStatus.ENDED -> LoadingState(label = "Waiting for build output")
                state.text.isEmpty() -> Text("This build produced no output.", Modifier.padding(24.dp))
                else -> {
                    val bg = Color(0xFF14110F)
                    val h = rememberScrollState()
                    LaunchedEffect(listState.isScrollInProgress) {
                        if (listState.isScrollInProgress) follow = !listState.canScrollForward
                    }
                    SelectionContainer {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .background(bg)
                                .then(if (wrap) Modifier else Modifier.horizontalScroll(h)),
                        ) {
                            itemsIndexed(lines) { i, line ->
                                val color = when {
                                    ERROR_LINE.containsMatchIn(line) -> Color(0xFFFF8A80)
                                    STEP_LINE.containsMatchIn(line) -> Color(0xFF8AB4F8)
                                    else -> Color(0xFFE8E2DC)
                                }
                                Row {
                                    Text(
                                        "${i + 1}".padStart(4),
                                        color = Color(0xFF6F6760),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(end = 10.dp),
                                    )
                                    Text(
                                        line,
                                        color = color,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                        softWrap = wrap,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
