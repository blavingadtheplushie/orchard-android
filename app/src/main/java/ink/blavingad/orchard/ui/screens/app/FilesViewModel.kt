package ink.blavingad.orchard.ui.screens.app

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.data.model.PodFileContent
import ink.blavingad.orchard.data.model.PodFileEntry
import ink.blavingad.orchard.data.model.PodFileListing
import ink.blavingad.orchard.data.model.PodFileWrite
import ink.blavingad.orchard.data.model.Pod
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.ensureOk
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.OrchardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody
import okio.buffer
import okio.sink
import okio.source
import java.io.File
import javax.inject.Inject

private const val MAX_UPLOAD_BYTES = 512L * 1024 * 1024

data class FilesUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val deployment: Deployment? = null,
    val pods: List<Pod> = emptyList(),
    val selectedPod: Pod? = null,
    val path: String = "/",
    val listing: PodFileListing? = null,
    val preview: PodFileContent? = null,
    val previewLoading: Boolean = false,
    val transferring: Boolean = false,
)

@HiltViewModel
class FilesViewModel @Inject constructor(
    savedState: SavedStateHandle,
    private val apiFactory: ApiFactory,
    @ApplicationContext private val context: Context,
) : OrchardViewModel() {
    private val deploymentId: String = checkNotNull(savedState["deploymentId"])
    private val _state = MutableStateFlow(FilesUiState())
    val state: StateFlow<FilesUiState> = _state.asStateFlow()
    private var loadGeneration = 0
    private var pendingDownload: PodFileEntry? = null

    init { load() }

    fun load(pod: Pod? = _state.value.selectedPod, path: String = _state.value.path) {
        val generation = ++loadGeneration
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            try {
                val api = apiFactory.api()
                val dep = api.deployment(deploymentId)
                // The file browser uses the same live pod endpoint as Orchard's web UI.
                // Unlike the deployment detail, this endpoint returns a bare JSON array.
                val pods = api.deploymentPods(deploymentId)
                val selected = pod?.let { chosen -> pods.firstOrNull { it.name == chosen.name } }
                    ?: pods.firstOrNull { it.status == "ready" || it.status == "running" }
                    ?: pods.firstOrNull()
                if (selected == null) {
                    _state.value = FilesUiState(loading = false, deployment = dep, error = "No pod is available. Start the app to browse its files.")
                    return@launch
                }
                val listing = api.listFiles(selected.name, dep.namespace!!, path)
                if (generation != loadGeneration) return@launch
                _state.value = _state.value.copy(
                    loading = false,
                    deployment = dep,
                    pods = pods,
                    selectedPod = selected,
                    path = listing.path,
                    listing = listing,
                    preview = null,
                )
            } catch (e: Exception) {
                if (generation == loadGeneration) {
                    _state.value = _state.value.copy(loading = false, error = e.friendly())
                }
            }
        }
    }

    fun selectPod(pod: Pod) = load(pod = pod, path = "/")

    fun open(entry: PodFileEntry) {
        if (entry.isDirectory) {
            load(path = childPath(_state.value.path, entry.name))
        } else if (entry.isFile) {
            preview(entry)
        } else {
            say("Symbolic links can't be opened in the app yet.")
        }
    }

    fun up() {
        val path = _state.value.path
        if (path != "/") load(path = parentPath(path))
    }

    fun refresh() = load()

    fun closePreview() {
        _state.value = _state.value.copy(preview = null, previewLoading = false)
    }

    private fun preview(entry: PodFileEntry) {
        val s = _state.value
        val dep = s.deployment ?: return
        val pod = s.selectedPod ?: return
        val path = childPath(s.path, entry.name)
        _state.value = s.copy(previewLoading = true)
        viewModelScope.launch {
            try {
                val content = apiFactory.api().readFile(pod.name, dep.namespace!!, path)
                _state.value = _state.value.copy(preview = content, previewLoading = false)
            } catch (e: Exception) {
                _state.value = _state.value.copy(previewLoading = false)
                say(e.friendly())
            }
        }
    }

    fun saveFile(content: String, expectedMtime: Long?) = action("save", "File saved", { closePreview() }) {
        val s = _state.value
        val file = s.preview ?: return@action
        apiFactory.api().writeFile(
            s.selectedPod!!.name, s.deployment!!.namespace!!, file.path, body = PodFileWrite(content, expectedMtime),
        ).ensureOk()
        refresh()
    }

    fun createFolder(name: String) = action("folder", "Folder created") {
        val s = _state.value
        apiFactory.api().makeFolder(
            s.selectedPod!!.name, s.deployment!!.namespace!!, childPath(s.path, name),
        ).ensureOk()
        refresh()
    }

    fun rename(entry: PodFileEntry, name: String) = action("rename", "Renamed") {
        val s = _state.value
        apiFactory.api().moveFile(
            s.selectedPod!!.name, s.deployment!!.namespace!!,
            childPath(s.path, entry.name), childPath(s.path, name),
        ).ensureOk()
        refresh()
    }

    fun delete(entry: PodFileEntry) = action("delete-file", "Deleted") {
        val s = _state.value
        apiFactory.api().deleteFile(
            s.selectedPod!!.name, s.deployment!!.namespace!!, childPath(s.path, entry.name),
        ).ensureOk()
        refresh()
    }

    fun upload(uri: Uri) {
        if (_state.value.transferring) return
        viewModelScope.launch {
            _state.value = _state.value.copy(transferring = true)
            try {
                val size = context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
                val displayName = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "upload"
                if (size > MAX_UPLOAD_BYTES) throw IllegalArgumentException("This file is too large (512 MiB maximum).")
                val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
                val body = object : RequestBody() {
                    override fun contentType() = mime.toMediaType()
                    override fun contentLength() = size
                    override fun writeTo(sink: okio.BufferedSink) {
                        context.contentResolver.openInputStream(uri)?.source()?.use { source -> sink.writeAll(source) }
                            ?: throw IllegalArgumentException("Android couldn't open this file.")
                    }
                }
                val s = _state.value
                apiFactory.api().uploadFile(
                    s.selectedPod!!.name, s.deployment!!.namespace!!,
                    childPath(s.path, displayName), overwrite = true, body = body,
                ).ensureOk()
                say("File uploaded")
                refresh()
            } catch (e: Exception) {
                say(e.friendly())
            } finally {
                _state.value = _state.value.copy(transferring = false)
            }
        }
    }

    fun downloadPending() {
        pendingDownload?.let { entry ->
            pendingDownload = null
            download(entry)
        }
    }

    fun download(entry: PodFileEntry) {
        if (_state.value.transferring) return
        pendingDownload = entry
        if (android.os.Build.VERSION.SDK_INT <= 28 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            say("Allow storage access, then try the download again.")
            return
        }
        pendingDownload = null
        viewModelScope.launch {
            _state.value = _state.value.copy(transferring = true)
            try {
                val s = _state.value
                val response = apiFactory.api().downloadFile(
                    s.selectedPod!!.name, s.deployment!!.namespace!!, childPath(s.path, entry.name),
                )
                if (!response.isSuccessful) throw retrofit2.HttpException(response)
                val body = response.body() ?: throw IllegalStateException("Orchard returned an empty download.")
                val downloads = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
                withContext(Dispatchers.IO) {
                    downloads.mkdirs()
                    var destination = File(downloads, entry.name)
                    var index = 1
                    while (destination.exists()) {
                        destination = File(downloads, "${entry.name.substringBeforeLast('.')}-$index.${entry.name.substringAfterLast('.', "")}".trimEnd('.'))
                        index++
                    }
                    body.source().use { input ->
                        destination.sink().buffer().use { output -> output.writeAll(input) }
                    }
                }
                say("Saved in Downloads/${entry.name}")
            } catch (e: Exception) {
                say(e.friendly())
            } finally {
                _state.value = _state.value.copy(transferring = false)
            }
        }
    }
}

fun parentPath(path: String): String {
    val trimmed = path.trimEnd('/')
    if (trimmed.isEmpty()) return "/"
    return trimmed.substringBeforeLast('/', "").ifEmpty { "/" }
}

fun childPath(parent: String, name: String): String =
    if (parent == "/") "/$name" else "${parent.trimEnd('/')}/$name"
