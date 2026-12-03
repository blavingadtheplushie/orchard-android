package ink.blavingad.orchard.ui.screens.app

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ink.blavingad.orchard.data.model.BuildRun
import ink.blavingad.orchard.data.model.ImageHistoryEntry
import ink.blavingad.orchard.ui.BuildProgress
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.SectionHeader
import ink.blavingad.orchard.ui.StatusBadge
import ink.blavingad.orchard.ui.Tag
import ink.blavingad.orchard.ui.durationBetween
import ink.blavingad.orchard.ui.relativeTime
import ink.blavingad.orchard.ui.shortSha
import ink.blavingad.orchard.ui.statusLabel
import ink.blavingad.orchard.ui.theme.MonoStyle
import ink.blavingad.orchard.ui.theme.OrchardTokens

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BuildsTab(viewModel: AppDetailViewModel, active: Boolean, onOpenBuild: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val builds by viewModel.builds.collectAsStateWithLifecycle()
    val buildLog by viewModel.buildLog.collectAsStateWithLifecycle()
    val logStatus by viewModel.buildLogStatus.collectAsStateWithLifecycle()
    val dep = state.deployment ?: return

    LaunchedEffect(active) { if (active) viewModel.loadBuilds() }
    DisposableEffect(active, dep.isBuilding) {
        if (active) viewModel.startBuildLog()
        onDispose { if (active) viewModel.stopBuildLog() }
    }

    if (!dep.isGit && (builds?.isEmpty() != false)) {
        EmptyState(
            icon = Icons.Outlined.Inventory2,
            title = "Runs a prebuilt image",
            subtitle = "This app pulls ${dep.image ?: "an image"}, so Orchard doesn't build it. Releases lists every image it has run.",
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "current") {
            OrchardCard(
                containerColor = if (dep.isBuilding) OrchardTokens.status.progressContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (dep.isBuilding) "Building now" else "Latest build", style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                dep.isBuilding -> dep.buildStep?.let { statusLabel(it) } ?: "Queued"
                                else -> statusLabel(dep.buildStatus)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusBadge(if (dep.isBuilding) "building" else dep.buildStatus)
                }
                if (dep.isBuilding) BuildProgress()
                LogPreview(buildLog, logStatus)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { onOpenBuild("current") }, shapes = ButtonDefaults.shapes()) {
                        Icon(Icons.Outlined.Fullscreen, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Full log")
                    }
                    if (dep.isBuilding) {
                        OutlinedButton(onClick = viewModel::cancelBuild, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Outlined.Block, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel")
                        }
                    } else if (dep.isGit) {
                        OutlinedButton(onClick = viewModel::rebuild, shapes = ButtonDefaults.shapes()) {
                            Icon(Icons.Outlined.RocketLaunch, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Rebuild")
                        }
                    }
                }
            }
        }
        item(key = "h") { SectionHeader("History") }
        when {
            builds == null -> item(key = "loading") { LoadingState() }
            builds!!.isEmpty() -> item(key = "empty") {
                Text(
                    "No builds recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(4.dp),
                )
            }
            else -> items(builds!!, key = { it.id }) { run -> BuildRunRow(run) { onOpenBuild(run.id) } }
        }
    }
}

@Composable
private fun LogPreview(log: String, status: StreamStatus) {
    val tail = remember(log) { log.lineSequence().toList().takeLast(14).joinToString("\n") }
    val scroll = rememberScrollState()
    LaunchedEffect(tail) { scroll.scrollTo(scroll.maxValue) }
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp, max = 240.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .verticalScroll(scroll)
            .horizontalScroll(rememberScrollState())
            .padding(12.dp),
    ) {
        Text(
            when {
                tail.isNotBlank() -> tail
                status == StreamStatus.CONNECTING -> "Connecting to the build log…"
                status == StreamStatus.ERROR -> "Couldn't load the build log."
                else -> "No build output."
            },
            style = MonoStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            softWrap = false,
        )
    }
}

@Composable
private fun BuildRunRow(run: BuildRun, onClick: () -> Unit) {
    OrchardCard(onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    run.commitMessage?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                        ?: run.detail ?: "${statusLabel(run.triggerType)} build",
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        shortSha(run.commitSha),
                        run.branch,
                        run.commitAuthorUsername,
                        relativeTime(run.finishedAt ?: run.startedAt ?: run.createdAt),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            StatusBadge(run.status)
            run.triggerType?.let { Tag(statusLabel(it)) }
            durationBetween(run.startedAt, run.finishedAt)?.let { Tag(it) }
        }
    }
}

// ---------------------------------------------------------------- releases

@Composable
fun ReleasesTab(viewModel: AppDetailViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val dep = state.deployment ?: return
    var target by remember { mutableStateOf<ImageHistoryEntry?>(null) }

    if (dep.imageHistory.isEmpty()) {
        EmptyState(Icons.Outlined.History, "No releases yet", "Each successful deploy shows up here, and you can roll back to any of them.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(dep.imageHistory, key = { it.id }) { entry ->
            OrchardCard(
                containerColor = if (entry.isActive) OrchardTokens.status.healthyContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.surfaceContainerLow,
                contentPadding = 14.dp,
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            entry.commitMessage?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                                ?: entry.tag ?: entry.image ?: "Release",
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(
                                shortSha(entry.commitSha),
                                entry.branch,
                                entry.commitAuthorUsername ?: entry.commitAuthorName ?: entry.triggeredBy?.label,
                                relativeTime(entry.buildCompletedAt ?: entry.createdAt),
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (entry.isActive) {
                        Tag("Live", color = OrchardTokens.status.healthy, container = OrchardTokens.status.healthyContainer)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    entry.triggerType?.let { Tag(statusLabel(it)) }
                    Spacer(Modifier.width(6.dp))
                    durationBetween(entry.buildStartedAt, entry.buildCompletedAt)?.let { Tag("built in $it") }
                    Spacer(Modifier.weight(1f))
                    if (!entry.isActive) {
                        TextButton(onClick = { target = entry }, enabled = busy == null) {
                            Icon(Icons.Outlined.Restore, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Roll back")
                        }
                    }
                }
            }
        }
    }

    target?.let { entry ->
        ConfirmDialog(
            title = "Roll back to this release?",
            text = "${dep.label} goes back to ${shortSha(entry.commitSha) ?: entry.tag ?: "this image"}. " +
                "Environment variables stay as they are now.",
            confirmLabel = "Roll back",
            icon = Icons.Outlined.Restore,
            onConfirm = { target = null; viewModel.rollbackTo(entry) },
            onDismiss = { target = null },
        )
    }
}
