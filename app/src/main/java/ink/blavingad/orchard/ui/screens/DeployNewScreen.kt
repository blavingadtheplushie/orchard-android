package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.CreateDeploymentRequest
import ink.blavingad.orchard.data.model.CreateFromGithubRequest
import ink.blavingad.orchard.data.remote.ApiFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DeployNewUiState(
    val busy: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class DeployNewViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val apiFactory: ApiFactory,
) : ViewModel() {

    val projectId: String = checkNotNull(savedStateHandle["projectId"])

    private val _state = MutableStateFlow(DeployNewUiState())
    val state: StateFlow<DeployNewUiState> = _state

    fun deployFromGithub(
        name: String,
        repoUrl: String,
        branch: String,
        dockerfilePath: String?,
        port: Int?,
        onDone: () -> Unit,
    ) {
        if (name.isBlank() || repoUrl.isBlank()) {
            _state.value = DeployNewUiState(error = "Name and repository are required")
            return
        }
        _state.value = DeployNewUiState(busy = true)
        viewModelScope.launch {
            try {
                apiFactory.api().createDeploymentFromGithub(
                    projectId,
                    CreateFromGithubRequest(
                        name = name.trim(),
                        repoUrl = repoUrl.trim(),
                        branch = branch.trim().ifBlank { "main" },
                        dockerfilePath = dockerfilePath?.trim()?.ifBlank { null },
                        port = port,
                    ),
                )
                _state.value = DeployNewUiState()
                onDone()
            } catch (e: Exception) {
                _state.value = DeployNewUiState(error = e.message ?: "Could not create app")
            }
        }
    }

    fun deployFromImage(
        name: String,
        image: String,
        port: Int?,
        onDone: () -> Unit,
    ) {
        if (name.isBlank() || image.isBlank()) {
            _state.value = DeployNewUiState(error = "Name and image are required")
            return
        }
        _state.value = DeployNewUiState(busy = true)
        viewModelScope.launch {
            try {
                apiFactory.api().createDeployment(
                    projectId,
                    CreateDeploymentRequest(
                        name = name.trim(),
                        image = image.trim(),
                        port = port,
                    ),
                )
                _state.value = DeployNewUiState()
                onDone()
            } catch (e: Exception) {
                _state.value = DeployNewUiState(error = e.message ?: "Could not create app")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DeployNewScreen(
    onDone: () -> Unit,
    onCancel: () -> Unit,
    viewModel: DeployNewViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()

    var source by rememberSaveable { mutableIntStateOf(0) } // 0 = github, 1 = image
    var name by rememberSaveable { mutableStateOf("") }
    var repoUrl by rememberSaveable { mutableStateOf("") }
    var branch by rememberSaveable { mutableStateOf("main") }
    var dockerfile by rememberSaveable { mutableStateOf("") }
    var image by rememberSaveable { mutableStateOf("") }
    var port by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        TopAppBar(
            title = { Text("Deploy new app") },
            navigationIcon = {
                IconButton(onClick = onCancel) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                }
            },
        )
        Column(Modifier.padding(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = source == 0,
                    onClick = { source = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = { Icon(Icons.Outlined.RocketLaunch, contentDescription = null, Modifier.size(16.dp)) },
                ) { Text("GitHub") }
                SegmentedButton(
                    selected = source == 1,
                    onClick = { source = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                ) { Text("Image") }
            }
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("App name") },
                singleLine = true,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))

            if (source == 0) {
                OutlinedTextField(
                    value = repoUrl,
                    onValueChange = { repoUrl = it },
                    label = { Text("Repository URL") },
                    placeholder = { Text("https://github.com/user/repo") },
                    singleLine = true,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = { Text("Branch") },
                    singleLine = true,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = dockerfile,
                    onValueChange = { dockerfile = it },
                    label = { Text("Dockerfile path (optional)") },
                    placeholder = { Text("./Dockerfile") },
                    singleLine = true,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                OutlinedTextField(
                    value = image,
                    onValueChange = { image = it },
                    label = { Text("Image") },
                    placeholder = { Text("nginx:alpine") },
                    singleLine = true,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = port,
                onValueChange = { port = it.filter { c -> c.isDigit() } },
                label = { Text("Port (optional)") },
                singleLine = true,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            )

            state.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = {
                    val portInt = port.toIntOrNull()
                    if (source == 0) {
                        viewModel.deployFromGithub(name, repoUrl, branch, dockerfile, portInt, onDone)
                    } else {
                        viewModel.deployFromImage(name, image, portInt, onDone)
                    }
                },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Deploy")
            }
        }
    }
}
