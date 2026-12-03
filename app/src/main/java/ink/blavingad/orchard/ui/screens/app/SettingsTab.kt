package ink.blavingad.orchard.ui.screens.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CallSplit
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ink.blavingad.orchard.ui.EnvEditor
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.theme.OrchardTokens
import ink.blavingad.orchard.ui.toEnvVars
import ink.blavingad.orchard.ui.toRow

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsTab(viewModel: AppDetailViewModel, onDelete: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val autoDeploy by viewModel.autoDeploy.collectAsStateWithLifecycle()
    val dep = state.deployment ?: return
    val idle = busy == null

    LaunchedEffect(dep.id, dep.isGit) { if (dep.isGit) viewModel.loadAutoDeploy() }

    // Local drafts, reset whenever the server copy changes.
    var name by remember(dep.displayName, dep.name) { mutableStateOf(dep.label) }
    var replicas by remember(dep.replicas) { mutableIntStateOf(dep.replicas) }
    var cpu by remember(dep.cpuRequestMilli) { mutableStateOf(dep.cpuRequestMilli?.toString().orEmpty()) }
    var mem by remember(dep.memoryRequestBytes) {
        mutableStateOf(dep.memoryRequestBytes?.let { (it / (1024 * 1024)).toString() }.orEmpty())
    }
    var image by remember(dep.image) { mutableStateOf(dep.image.orEmpty()) }
    val envKey = dep.envVars.joinToString("|") { "${it.key}=${it.value}:${it.secret}" }
    val envRows = remember(envKey) { mutableStateListOf(*dep.envVars.map { it.toRow() }.toTypedArray()) }
    val envDirty = envRows.toEnvVars() != dep.envVars.map { it.copy() }
    var branch by remember(autoDeploy?.branch, dep.githubBranch) {
        mutableStateOf(autoDeploy?.branch ?: dep.githubBranch ?: "main")
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 48.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "name") {
            OrchardCard {
                CardTitle("Name", Icons.Outlined.Badge)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Display name") },
                    supportingText = { Text("Internal name: ${dep.name}") },
                    modifier = Modifier.fillMaxWidth(),
                )
                SaveRow(
                    visible = name.isNotBlank() && name.trim() != dep.label,
                    enabled = idle,
                    onReset = { name = dep.label },
                    onSave = { viewModel.rename(name) },
                )
            }
        }

        item(key = "scale") {
            OrchardCard {
                CardTitle("Replicas", Icons.Outlined.Layers)
                Text(
                    "Pods running this app. More replicas share the traffic and survive a node going down.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    FilledTonalIconButton(onClick = { if (replicas > 1) replicas-- }, enabled = idle && replicas > 1) {
                        Icon(Icons.Outlined.Remove, "Fewer")
                    }
                    Text(
                        "$replicas",
                        style = MaterialTheme.typography.headlineMedium,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    )
                    FilledIconButton(onClick = { if (replicas < 20) replicas++ }, enabled = idle && replicas < 20) {
                        Icon(Icons.Outlined.Add, "More")
                    }
                }
                SaveRow(
                    visible = replicas != dep.replicas,
                    enabled = idle,
                    saveLabel = "Scale to $replicas",
                    onReset = { replicas = dep.replicas },
                    onSave = { viewModel.scale(replicas) },
                )
            }
        }

        item(key = "resources") {
            OrchardCard {
                CardTitle("Resources", Icons.Outlined.Memory)
                Text(
                    "What each pod reserves. Leave empty for the organization default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = cpu,
                        onValueChange = { cpu = it.filter(Char::isDigit).take(6) },
                        label = { Text("CPU") },
                        suffix = { Text("m") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = mem,
                        onValueChange = { mem = it.filter(Char::isDigit).take(6) },
                        label = { Text("Memory") },
                        suffix = { Text("MiB") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(Triple("Small", "100", "128"), Triple("Medium", "250", "512"), Triple("Large", "500", "1024"), Triple("XL", "1000", "2048"))) { (label, c, m) ->
                        SuggestionChip(onClick = { cpu = c; mem = m }, label = { Text("$label · ${c}m / ${m}Mi") })
                    }
                }
                val origCpu = dep.cpuRequestMilli?.toString().orEmpty()
                val origMem = dep.memoryRequestBytes?.let { (it / (1024 * 1024)).toString() }.orEmpty()
                SaveRow(
                    visible = cpu != origCpu || mem != origMem,
                    enabled = idle,
                    onReset = { cpu = origCpu; mem = origMem },
                    onSave = { viewModel.saveResources(cpu.toIntOrNull(), mem.toIntOrNull()) },
                )
            }
        }

        item(key = "env") {
            OrchardCard {
                CardTitle("Environment", Icons.Outlined.DataObject, trailing = "${dep.envVars.size}")
                Text(
                    "Saving rolls the app out with the new values.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                EnvEditor(envRows, enabled = idle)
                SaveRow(
                    visible = envDirty,
                    enabled = idle,
                    saveLabel = "Save and redeploy",
                    onReset = {
                        envRows.clear()
                        envRows.addAll(dep.envVars.map { it.toRow() })
                    },
                    onSave = { viewModel.saveEnv(envRows.toEnvVars()) },
                )
            }
        }

        item(key = "source") {
            OrchardCard {
                CardTitle("Source", Icons.Outlined.CallSplit)
                if (dep.isGit) {
                    val ad = autoDeploy
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Deploy on push", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                ad?.message ?: if (ad?.enabled == true) "Every push to ${ad.branch} builds and deploys." else "Deploys only when you press Redeploy.",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ad?.message != null) OrchardTokens.status.progress else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = ad?.enabled ?: dep.autoDeployEnabled,
                            onCheckedChange = { viewModel.setAutoDeploy(it, branch) },
                            enabled = idle && branch.isNotBlank(),
                        )
                    }
                    OutlinedTextField(
                        value = branch,
                        onValueChange = { branch = it.trim() },
                        label = { Text("Branch") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if ((ad?.enabled == true) && branch != ad.branch) {
                        SaveRow(true, idle, "Use $branch", onReset = { branch = ad.branch.orEmpty() }, onSave = { viewModel.setAutoDeploy(true, branch) })
                    }
                } else {
                    OutlinedTextField(
                        value = image,
                        onValueChange = { image = it.trim() },
                        label = { Text("Image") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    SaveRow(
                        visible = image.isNotBlank() && image != dep.image,
                        enabled = idle,
                        saveLabel = "Deploy image",
                        onReset = { image = dep.image.orEmpty() },
                        onSave = { viewModel.updateImage(image) },
                    )
                }
            }
        }

        item(key = "danger") {
            OrchardCard(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)) {
                CardTitle("Danger zone", Icons.Outlined.WarningAmber)
                Text(
                    "Deleting removes the app, its domains, pods and release history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Button(
                    onClick = onDelete,
                    enabled = idle,
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Icon(Icons.Outlined.Delete, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete app")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SaveRow(
    visible: Boolean,
    enabled: Boolean,
    saveLabel: String = "Save",
    onReset: () -> Unit,
    onSave: () -> Unit,
) {
    androidx.compose.animation.AnimatedVisibility(visible) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            FilledTonalButton(onClick = onSave, enabled = enabled, shapes = ButtonDefaults.shapes()) { Text(saveLabel) }
            OutlinedButton(onClick = onReset, enabled = enabled, shapes = ButtonDefaults.shapes()) { Text("Reset") }
        }
    }
}
