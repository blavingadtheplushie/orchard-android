package ink.blavingad.orchard.ui.screens.app

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.AutoDeploy
import ink.blavingad.orchard.data.model.AutoDeployRequest
import ink.blavingad.orchard.data.model.BuildRun
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.data.model.DeploymentStats
import ink.blavingad.orchard.data.model.EnvVar
import ink.blavingad.orchard.data.model.ImageHistoryEntry
import ink.blavingad.orchard.data.model.MetricsResponse
import ink.blavingad.orchard.data.model.RenameRequest
import ink.blavingad.orchard.data.model.ScaleRequest
import ink.blavingad.orchard.data.model.SetEnvRequest
import ink.blavingad.orchard.data.model.UpdateImageRequest
import ink.blavingad.orchard.data.model.UpdateResourcesRequest
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.OrchardJson
import ink.blavingad.orchard.data.remote.ensureOk
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.data.remote.sse
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.StatusKind
import ink.blavingad.orchard.ui.statusKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject

enum class LogLevel { ERROR, WARN, INFO, DEBUG }

data class LogLine(
    val id: Long,
    val pod: String?,
    val ts: String?,
    val text: String,
    val level: LogLevel,
)

enum class StreamStatus { IDLE, CONNECTING, LIVE, ENDED, ERROR }

data class AppDetailState(
    val loading: Boolean = true,
    val error: String? = null,
    val deployment: Deployment? = null,
    val stats: DeploymentStats? = null,
)

data class MetricsUi(
    val hours: Int = 1,
    val loading: Boolean = false,
    val data: MetricsResponse? = null,
    val error: String? = null,
)

private val ANSI = Regex("\u001B\\[[;?0-9]*[A-Za-z]")
private val ERROR_RE = Regex("\\b(error|err|fatal|panic|exception|critical|traceback)\\b", RegexOption.IGNORE_CASE)
private val WARN_RE = Regex("\\b(warn|warning)\\b", RegexOption.IGNORE_CASE)
private val DEBUG_RE = Regex("\\b(debug|trace|verbose)\\b", RegexOption.IGNORE_CASE)

fun stripAnsi(s: String): String = ANSI.replace(s, "")

fun detectLevel(text: String): LogLevel {
    val head = text.take(240)
    if (head.trimStart().startsWith("{")) {
        val lvl = Regex("\"(level|severity|lvl)\"\\s*:\\s*\"?([A-Za-z0-9]+)").find(head)?.groupValues?.get(2)?.lowercase()
        when (lvl) {
            "error", "err", "fatal", "critical", "panic", "50", "60" -> return LogLevel.ERROR
            "warn", "warning", "40" -> return LogLevel.WARN
            "debug", "trace", "10", "20" -> return LogLevel.DEBUG
            "info", "30" -> return LogLevel.INFO
        }
    }
    return when {
        ERROR_RE.containsMatchIn(head) -> LogLevel.ERROR
        WARN_RE.containsMatchIn(head) -> LogLevel.WARN
        DEBUG_RE.containsMatchIn(head) -> LogLevel.DEBUG
        else -> LogLevel.INFO
    }
}

@HiltViewModel
class AppDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : OrchardViewModel() {

    val deploymentId: String = checkNotNull(savedStateHandle["deploymentId"])

    private val _state = MutableStateFlow(AppDetailState())
    val state: StateFlow<AppDetailState> = _state

    /** Web dashboard root of the active instance, for "Open in Orchard". */
    private val _webBase = MutableStateFlow<String?>(null)
    val webBase: StateFlow<String?> = _webBase

    private val _builds = MutableStateFlow<List<BuildRun>?>(null)
    val builds: StateFlow<List<BuildRun>?> = _builds

    private val _autoDeploy = MutableStateFlow<AutoDeploy?>(null)
    val autoDeploy: StateFlow<AutoDeploy?> = _autoDeploy

    private val _metrics = MutableStateFlow(MetricsUi())
    val metrics: StateFlow<MetricsUi> = _metrics

    private val _logs = MutableStateFlow<List<LogLine>>(emptyList())
    val logs: StateFlow<List<LogLine>> = _logs
    private val _logStatus = MutableStateFlow(StreamStatus.IDLE)
    val logStatus: StateFlow<StreamStatus> = _logStatus
    private val _logPaused = MutableStateFlow(false)
    val logPaused: StateFlow<Boolean> = _logPaused
    private val pending = ArrayList<LogLine>()
    private var logJob: Job? = null
    private var nextLogId = 0L

    private val _buildLog = MutableStateFlow("")
    val buildLog: StateFlow<String> = _buildLog
    private val _buildLogStatus = MutableStateFlow(StreamStatus.IDLE)
    val buildLogStatus: StateFlow<StreamStatus> = _buildLogStatus
    private var buildLogJob: Job? = null

    init { load() }

    fun load() {
        _state.value = _state.value.copy(loading = _state.value.deployment == null, error = null)
        viewModelScope.launch {
            try {
                val session = apiFactory.session()
                _webBase.value = session.webBase
                val dep = session.api.deployment(deploymentId)
                _state.value = _state.value.copy(loading = false, deployment = dep)
                loadStats()
            } catch (e: Exception) {
                if (_state.value.deployment == null) {
                    _state.value = AppDetailState(loading = false, error = e.friendly())
                } else say(e.friendly())
            }
        }
    }

    /** Polled by the screen while it's visible; quicker while something moves. */
    suspend fun refreshQuietly() {
        runCatching {
            val dep = apiFactory.api().deployment(deploymentId)
            val wasBuilding = _state.value.deployment?.isBuilding == true
            _state.value = _state.value.copy(deployment = dep)
            if (wasBuilding && !dep.isBuilding) {
                // A build just finished: refresh what depends on it.
                loadBuilds()
                when (dep.buildStatus) {
                    "succeeded", "success", "deployed" -> say("Build finished")
                    "failed" -> say("Build failed")
                }
            }
        }
    }

    val isMoving: Boolean
        get() = _state.value.deployment?.let {
            it.isBuilding || statusKind(it.status) == StatusKind.PROGRESS
        } ?: false

    fun loadStats() {
        viewModelScope.launch {
            runCatching { apiFactory.api().stats(deploymentId) }
                .onSuccess { _state.value = _state.value.copy(stats = it) }
        }
    }

    fun loadBuilds() {
        viewModelScope.launch {
            runCatching { apiFactory.api().buildRuns(deploymentId) }
                .onSuccess { _builds.value = it }
                .onFailure { if (_builds.value == null) _builds.value = emptyList() }
        }
    }

    fun loadAutoDeploy() {
        viewModelScope.launch {
            runCatching { apiFactory.api().autoDeploy(deploymentId) }.onSuccess { _autoDeploy.value = it }
        }
    }

    fun loadMetrics(hours: Int = _metrics.value.hours) {
        _metrics.value = _metrics.value.copy(hours = hours, loading = true, error = null)
        viewModelScope.launch {
            try {
                val end = System.currentTimeMillis()
                val start = end - hours * 3_600_000L
                val step = maxOf(15_000L, (end - start) / 120)
                val data = apiFactory.api().metrics(deploymentId, start, end, step)
                _metrics.value = _metrics.value.copy(loading = false, data = data)
            } catch (e: Exception) {
                _metrics.value = _metrics.value.copy(loading = false, error = e.friendly())
            }
        }
    }

    // ---------------------------------------------------------------- runtime logs

    fun startLogs() {
        if (logJob?.isActive == true) return
        _logStatus.value = StreamStatus.CONNECTING
        logJob = viewModelScope.launch {
            try {
                val session = apiFactory.session()
                session.sse("observe/deployments/$deploymentId/logs/stream?tailLines=300").collect { ev ->
                    val obj = runCatching { OrchardJson.parseToJsonElement(ev.data) as? JsonObject }.getOrNull()
                        ?: return@collect
                    _logStatus.value = StreamStatus.LIVE
                    val lines = obj["lines"] as? JsonArray
                    when {
                        lines != null -> appendLines(lines.mapNotNull { el ->
                            val o = el as? JsonObject ?: return@mapNotNull null
                            val text = stripAnsi(o["line"]?.jsonPrimitive?.content.orEmpty())
                            LogLine(
                                id = nextLogId++,
                                pod = o["pod"]?.jsonPrimitive?.content,
                                ts = o["ts"]?.jsonPrimitive?.content,
                                text = text,
                                level = detectLevel(text),
                            )
                        })
                        (obj["done"] as? JsonPrimitive)?.booleanOrNull == true -> _logStatus.value = StreamStatus.ENDED
                    }
                }
                if (_logStatus.value != StreamStatus.ENDED) _logStatus.value = StreamStatus.ENDED
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Live tail unavailable (older instance, proxy): fall back to a snapshot.
                _logStatus.value = StreamStatus.ERROR
                runCatching { apiFactory.api().structuredLogs(deploymentId) }.onSuccess { res ->
                    if (_logs.value.isEmpty()) {
                        _logs.value = res.entries.map {
                            val text = stripAnsi(it.lines.joinToString("\n").ifBlank { it.raw ?: it.message.orEmpty() })
                            LogLine(nextLogId++, null, it.timestamp, text, detectLevel(text))
                        }.takeLast(MAX_LOGS)
                    }
                }
            }
        }
    }

    private fun appendLines(new: List<LogLine>) {
        if (new.isEmpty()) return
        if (_logPaused.value) {
            pending += new
            if (pending.size > MAX_LOGS) pending.subList(0, pending.size - MAX_LOGS).clear()
            return
        }
        _logs.value = (_logs.value + new).takeLast(MAX_LOGS)
    }

    fun stopLogs() {
        logJob?.cancel()
        logJob = null
        if (_logStatus.value != StreamStatus.ERROR) _logStatus.value = StreamStatus.IDLE
    }

    fun restartLogs() {
        stopLogs()
        _logs.value = emptyList()
        startLogs()
    }

    fun setPaused(paused: Boolean) {
        _logPaused.value = paused
        if (!paused && pending.isNotEmpty()) {
            _logs.value = (_logs.value + pending).takeLast(MAX_LOGS)
            pending.clear()
        }
    }

    fun clearLogs() {
        _logs.value = emptyList()
        pending.clear()
    }

    // ---------------------------------------------------------------- build log

    /** Streams the current build's log (or shows the last one if idle). */
    fun startBuildLog() {
        if (buildLogJob?.isActive == true) return
        _buildLogStatus.value = StreamStatus.CONNECTING
        buildLogJob = viewModelScope.launch {
            try {
                val session = apiFactory.session()
                val sb = StringBuilder()
                session.sse("observe/deployments/$deploymentId/build-logs/stream").collect { ev ->
                    val obj = runCatching { OrchardJson.parseToJsonElement(ev.data) as? JsonObject }.getOrNull()
                        ?: return@collect
                    if ((obj["reset"] as? JsonPrimitive)?.booleanOrNull == true) sb.setLength(0)
                    (obj["chunk"] as? JsonPrimitive)?.content?.let {
                        sb.append(stripAnsi(it))
                        _buildLog.value = sb.toString()
                        _buildLogStatus.value = StreamStatus.LIVE
                    }
                    if ((obj["done"] as? JsonPrimitive)?.booleanOrNull == true) {
                        _buildLogStatus.value = StreamStatus.ENDED
                    }
                }
                _buildLogStatus.value = StreamStatus.ENDED
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { apiFactory.api().currentBuildLogs(deploymentId) }
                    .onSuccess {
                        _buildLog.value = stripAnsi(it.logs.orEmpty())
                        _buildLogStatus.value = StreamStatus.ENDED
                    }
                    .onFailure { _buildLogStatus.value = StreamStatus.ERROR }
            }
        }
    }

    fun stopBuildLog() {
        buildLogJob?.cancel()
        buildLogJob = null
    }

    // ---------------------------------------------------------------- actions

    private suspend fun refreshAfter() {
        runCatching { _state.value = _state.value.copy(deployment = apiFactory.api().deployment(deploymentId)) }
    }

    fun restart() = action("restart", "Restarting", ::refreshAfter) { apiFactory.api().restart(deploymentId).ensureOk() }

    fun rebuild() = action("rebuild", "Build started", {
        refreshAfter(); loadBuilds(); stopBuildLog(); _buildLog.value = ""; startBuildLog()
    }) { apiFactory.api().rebuild(deploymentId).ensureOk() }

    fun cancelBuild() = action("cancel", "Build cancelled", { refreshAfter(); loadBuilds() }) {
        apiFactory.api().cancelBuild(deploymentId).ensureOk()
    }

    fun stop() = action("stop", "Stopped", ::refreshAfter) { apiFactory.api().stop(deploymentId).ensureOk() }

    fun start() = action("start", "Starting", ::refreshAfter) { apiFactory.api().start(deploymentId).ensureOk() }

    fun rollbackTo(entry: ImageHistoryEntry) = action("rollback", "Rolling back", ::refreshAfter) {
        apiFactory.api().rollbackTo(deploymentId, entry.id).ensureOk()
    }

    fun scale(replicas: Int) = action("scale", "Scaled to $replicas", ::refreshAfter) {
        apiFactory.api().scale(deploymentId, ScaleRequest(replicas)).ensureOk()
    }

    fun rename(name: String) = action("rename", "Renamed", ::refreshAfter) {
        apiFactory.api().rename(deploymentId, RenameRequest(name.trim())).ensureOk()
    }

    fun saveEnv(env: List<EnvVar>) = action("env", "Environment saved, rolling out", ::refreshAfter) {
        apiFactory.api().setEnv(deploymentId, SetEnvRequest(env)).ensureOk()
    }

    fun saveResources(cpuMilli: Int?, memoryMiB: Int?) = action("resources", "Resources updated", ::refreshAfter) {
        apiFactory.api().setResources(
            deploymentId,
            UpdateResourcesRequest(cpuMilli, memoryMiB?.let { it.toLong() * 1024 * 1024 }),
        ).ensureOk()
    }

    fun updateImage(image: String) = action("image", "Image updated, rolling out", ::refreshAfter) {
        apiFactory.api().updateImage(deploymentId, UpdateImageRequest(image.trim())).ensureOk()
    }

    fun setAutoDeploy(enabled: Boolean, branch: String) = action(
        "autodeploy",
        if (enabled) "Auto-deploy on" else "Auto-deploy off",
        { loadAutoDeploy(); refreshAfter() },
    ) {
        val api = apiFactory.api()
        if (enabled) api.enableAutoDeploy(deploymentId, AutoDeployRequest(branch.trim())).ensureOk()
        else api.disableAutoDeploy(deploymentId).ensureOk()
    }

    fun delete(onDone: () -> Unit) = action("delete", "App deleted", { onDone() }) {
        apiFactory.api().deleteDeployment(deploymentId).ensureOk()
    }

    override fun onCleared() {
        logJob?.cancel()
        buildLogJob?.cancel()
        super.onCleared()
    }

    companion object {
        const val MAX_LOGS = 3000
    }
}
