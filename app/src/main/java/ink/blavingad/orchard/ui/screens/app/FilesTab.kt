package ink.blavingad.orchard.ui.screens.app

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import ink.blavingad.orchard.data.model.PodFileEntry
import ink.blavingad.orchard.data.model.Pod
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.theme.MonoStyle
import java.text.DecimalFormat
import java.util.Date

@Composable
fun FilesTab(viewModel: FilesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsState()
    var newFolder by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PodFileEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<PodFileEntry?>(null) }
    val uploadLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.upload(uri)
    }
    val storagePermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) viewModel.downloadPending()
    }

    Box(Modifier.fillMaxSize()) {
        when {
            state.loading && state.listing == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            state.error != null && state.listing == null -> Column(Modifier.padding(16.dp)) {
                ErrorState(state.error!!, viewModel::refresh)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = viewModel::refresh, shapes = ButtonDefaults.shapes()) { Text("Try again") }
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Files", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { uploadLauncher.launch(arrayOf("*/*")) }, enabled = state.listing?.writable == true && !state.transferring) {
                            Icon(Icons.Outlined.Upload, "Upload a file")
                        }
                        IconButton(onClick = { newFolder = true }, enabled = state.listing?.writable == true) {
                            Icon(Icons.Outlined.CreateNewFolder, "New folder")
                        }
                        IconButton(onClick = viewModel::refresh, enabled = !state.loading) {
                            Icon(Icons.Outlined.Refresh, "Refresh")
                        }
                    }
                }
                if (state.pods.size > 1) {
                    item {
                        var podsOpen by remember { mutableStateOf(false) }
                        Box {
                            OutlinedButton(onClick = { podsOpen = true }, shapes = ButtonDefaults.shapes()) {
                                Text(state.selectedPod?.name ?: "Choose a pod", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            DropdownMenu(expanded = podsOpen, onDismissRequest = { podsOpen = false }) {
                                state.pods.forEach { pod ->
                                    DropdownMenuItem(
                                        text = { Text("${pod.name} · ${pod.status}") },
                                        onClick = { podsOpen = false; viewModel.selectPod(pod) },
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = viewModel::up, enabled = state.path != "/" && !state.loading) {
                            Icon(Icons.Outlined.ArrowUpward, "Parent folder")
                        }
                        Text(
                            state.path,
                            style = MonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                        )
                        if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                state.error?.let { item { ErrorState(it, viewModel::refresh) } }
                state.listing?.let { listing ->
                    if (!listing.writable) item { Text("Read only", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelLarge) }
                    if (listing.truncated) item { Text("This folder has more entries than Orchard can show.", color = MaterialTheme.colorScheme.tertiary) }
                    if (listing.entries.isEmpty()) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(vertical = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Outlined.Folder, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(8.dp))
                                Text("This folder is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    items(listing.entries, key = { "${it.kind}:${it.name}" }) { entry ->
                        FileRow(
                            entry = entry,
                            writable = listing.writable,
                            transferring = state.transferring,
                            onOpen = { viewModel.open(entry) },
                            onRename = { renameTarget = entry },
                            onDelete = { deleteTarget = entry },
                            onDownload = {
                                viewModel.download(entry)
                                if (android.os.Build.VERSION.SDK_INT <= 28) storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            },
                        )
                    }
                    if (listing.mounts.isNotEmpty()) {
                        item {
                            Spacer(Modifier.height(8.dp))
                            Text("MOUNTS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        items(listing.mounts, key = { it.path }) { mount ->
                            ListItem(
                                headlineContent = { Text(mount.path, style = MonoStyle) },
                                supportingContent = { Text(listOfNotNull(mount.volume, mount.type, if (mount.readOnly) "read only" else "writable").joinToString(" · ")) },
                                leadingContent = { Icon(Icons.Outlined.Folder, null) },
                                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                            )
                        }
                    }
                }
            }
        }
        if (state.previewLoading) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }

    state.preview?.let { file ->
        FilePreviewDialog(
            name = file.path.substringAfterLast('/'),
            content = file.content.orEmpty(),
            binary = file.binary,
            truncated = file.truncated,
            writable = state.listing?.writable == true,
            saving = viewModel.busy.collectAsState().value == "save",
            onDismiss = viewModel::closePreview,
            onSave = { viewModel.saveFile(it, file.mtime) },
        )
    }
    if (newFolder) {
        FileNameDialog("New folder", "Create", onDismiss = { newFolder = false }) {
            newFolder = false
            viewModel.createFolder(it)
        }
    }
    renameTarget?.let { entry ->
        FileNameDialog("Rename ${entry.name}", "Rename", initial = entry.name, onDismiss = { renameTarget = null }) {
            renameTarget = null
            viewModel.rename(entry, it)
        }
    }
    deleteTarget?.let { entry ->
        ConfirmDialog(
            title = "Delete ${entry.name}?",
            text = if (entry.isDirectory) "This folder and everything inside it will be permanently deleted." else "This file will be permanently deleted.",
            confirmLabel = "Delete",
            destructive = true,
            icon = Icons.Outlined.Delete,
            onConfirm = { deleteTarget = null; viewModel.delete(entry) },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun FileRow(
    entry: PodFileEntry,
    writable: Boolean,
    transferring: Boolean,
    onOpen: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onDownload: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        ListItem(
            headlineContent = { Text(entry.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            supportingContent = {
                Text(buildString {
                    append(if (entry.isDirectory) "Folder" else formatBytes(entry.size ?: 0))
                    entry.mtime?.let {
                        append(" · ")
                        append(DateUtils.getRelativeTimeSpanString(it * 1000, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS))
                    }
                    entry.linkTo?.let { append(" → $it") }
                }, maxLines = 1, overflow = TextOverflow.Ellipsis)
            },
            leadingContent = {
                Icon(
                    when (entry.kind) {
                        "dir" -> Icons.Outlined.Folder
                        "symlink" -> Icons.Outlined.Link
                        else -> Icons.Outlined.Description
                    },
                    null,
                    tint = if (entry.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            trailingContent = {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "File actions") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (entry.isFile) DropdownMenuItem(text = { Text("Download") }, leadingIcon = { Icon(Icons.Outlined.Download, null) }, enabled = !transferring, onClick = { menu = false; onDownload() })
                        DropdownMenuItem(text = { Text("Rename") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, enabled = writable, onClick = { menu = false; onRename() })
                        DropdownMenuItem(text = { Text("Delete") }, leadingIcon = { Icon(Icons.Outlined.Delete, null) }, enabled = writable, onClick = { menu = false; onDelete() })
                    }
                }
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        )
    }
}

@Composable
private fun FileNameDialog(title: String, confirm: String, initial: String = "", onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable(title, initial) { mutableStateOf(initial) }
    val valid = name.isNotBlank() && !name.contains('/') && name != "." && name != ".."
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                isError = name.isNotEmpty() && !valid,
                supportingText = if (name.contains('/')) { { Text("Use a name, not a path.") } } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(name.trim()) }, enabled = valid) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun FilePreviewDialog(
    name: String,
    content: String,
    binary: Boolean,
    truncated: Boolean,
    writable: Boolean,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var edited by rememberSaveable(name, content) { mutableStateOf(content) }
    var editing by rememberSaveable(name) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                if (binary) {
                    Text("This is a binary file. Download it instead of editing it here.")
                } else {
                    if (truncated) Text("Only the first part of this large file is shown; editing is disabled.", color = MaterialTheme.colorScheme.tertiary)
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().height(360.dp),
                    ) {
                        if (editing) {
                            BasicTextField(
                                value = edited,
                                onValueChange = { edited = it },
                                textStyle = MonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxSize().padding(12.dp),
                            )
                        } else {
                            Text(edited, style = MonoStyle, modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (editing) {
                FilledTonalButton(onClick = { onSave(edited) }, enabled = !saving, shapes = ButtonDefaults.shapes()) { Text(if (saving) "Saving…" else "Save") }
            } else if (!binary && writable && !truncated) {
                TextButton(onClick = { editing = true }) { Text("Edit") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${DecimalFormat("#.#").format(bytes / 1024.0)} KB"
    bytes < 1024 * 1024 * 1024 -> "${DecimalFormat("#.#").format(bytes / 1024.0 / 1024.0)} MB"
    else -> "${DecimalFormat("#.#").format(bytes / 1024.0 / 1024.0 / 1024.0)} GB"
}
