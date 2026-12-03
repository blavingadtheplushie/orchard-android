package ink.blavingad.orchard.ui.screens.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.data.model.DeploymentStats
import ink.blavingad.orchard.ui.BuildProgress
import ink.blavingad.orchard.ui.InfoRow
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.SectionHeader
import ink.blavingad.orchard.ui.StatusDot
import ink.blavingad.orchard.ui.Tag
import ink.blavingad.orchard.ui.copyToClipboard
import ink.blavingad.orchard.ui.formatBytes
import ink.blavingad.orchard.ui.formatNumber
import ink.blavingad.orchard.ui.relativeTime
import ink.blavingad.orchard.ui.repoShortName
import ink.blavingad.orchard.ui.shortSha
import ink.blavingad.orchard.ui.statusLabel
import ink.blavingad.orchard.ui.theme.OrchardTokens

@Composable
fun OverviewTab(viewModel: AppDetailViewModel, onGoTo: (Int) -> Unit, onOpen: (String) -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val dep = state.deployment ?: return
    val context = LocalContext.current

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (dep.isBuilding) {
            item(key = "building") { BuildingCard(dep, onWatch = { onGoTo(TAB_BUILDS) }, onCancel = viewModel::cancelBuild) }
        }
        val problems = problemsOf(dep)
        if (problems.isNotEmpty()) {
            item(key = "problems") { ProblemsCard(problems, onLogs = { onGoTo(TAB_LOGS) }, onBuilds = { onGoTo(TAB_BUILDS) }) }
        }

        item(key = "stats") { StatsGrid(state.stats, dep) }

        item(key = "domains") {
            OrchardCard {
                CardTitle("Domains", Icons.Outlined.SwapVert)
                if (dep.ingresses.isEmpty()) {
                    Text(
                        "No public URL. Add one from the web dashboard to expose this app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                dep.ingresses.forEach { ing ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpen(ing.publicUrl) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                    ) {
                        Icon(
                            if (ing.tlsEnabled) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            if (ing.tlsEnabled) "HTTPS" else "HTTP",
                            Modifier.size(16.dp),
                            tint = if (ing.tlsEnabled) OrchardTokens.status.healthy else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            ing.host + (ing.path?.takeIf { it != "/" } ?: ""),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        IconButton(onClick = { copyToClipboard(context, "URL", ing.publicUrl) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Outlined.ContentCopy, "Copy URL", Modifier.size(18.dp))
                        }
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item(key = "pods") {
            OrchardCard {
                CardTitle("Pods", Icons.Outlined.Inventory2, trailing = "${dep.pods.size}")
                if (dep.pods.isEmpty()) {
                    Text(
                        if (dep.stopped) "Stopped. No pods are running." else "No pods yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                dep.pods.forEach { pod ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        StatusDot(pod.status)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                pod.name.takeLast(16),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                            Text(
                                listOfNotNull(
                                    statusLabel(pod.status),
                                    relativeTime(pod.startTime)?.let { "started $it" },
                                    pod.nodeName,
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (pod.restartCount > 0) {
                            Tag(
                                "${pod.restartCount} restarts",
                                color = OrchardTokens.status.progress,
                                container = OrchardTokens.status.progressContainer,
                            )
                        }
                    }
                }
            }
        }

        item(key = "source") {
            OrchardCard {
                CardTitle("Source", Icons.Outlined.AccountTree)
                if (dep.isGit) {
                    InfoRow("Repository", repoShortName(dep.githubRepo).orEmpty(), monospace = true)
                    dep.githubBranch?.let { InfoRow("Branch", it, monospace = true) }
                    InfoRow("Build", when (dep.buildType) {
                        "railpack" -> "Railpack" + (dep.framework?.let { " · $it" } ?: "")
                        else -> "Dockerfile" + (dep.dockerfilePath?.let { " · $it" } ?: "")
                    })
                    InfoRow("Auto-deploy", if (dep.autoDeployEnabled) "On push to ${dep.autoDeployBranch ?: dep.githubBranch ?: "branch"}" else "Off")
                } else {
                    InfoRow("Image", dep.image ?: "—", monospace = true, copyable = dep.image != null)
                }
                val live = dep.imageHistory.firstOrNull { it.isActive }
                if (live != null) {
                    Spacer(Modifier.height(4.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { onGoTo(TAB_RELEASES) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Outlined.Restore, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                live.commitMessage?.lineSequence()?.firstOrNull() ?: live.tag ?: "Current release",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                listOfNotNull(
                                    shortSha(live.commitSha),
                                    live.commitAuthorUsername ?: live.commitAuthorName ?: live.triggeredBy?.label,
                                    relativeTime(live.buildCompletedAt ?: live.createdAt),
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Tag("Live", color = OrchardTokens.status.healthy, container = OrchardTokens.status.healthyContainer)
                    }
                }
            }
        }

        item(key = "resources") {
            OrchardCard {
                CardTitle("Resources", Icons.Outlined.Memory)
                InfoRow("Replicas", if (dep.stopped) "0 (stopped, keeps ${dep.replicas})" else "${dep.replicas}")
                InfoRow("CPU request", dep.cpuRequestMilli?.let { "${it}m" } ?: "Org default")
                InfoRow("Memory request", dep.memoryRequestBytes?.let { formatBytes(it) } ?: "Org default")
                dep.deployStrategy?.let {
                    InfoRow("Strategy", if (it == "blueGreen") "Blue/green" else "Rolling update")
                }
                dep.createdAt?.let { InfoRow("Created", relativeTime(it) ?: it) }
            }
        }
    }
}

@Composable
fun CardTitle(text: String, icon: ImageVector, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 2.dp)) {
        Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BuildingCard(dep: Deployment, onWatch: () -> Unit, onCancel: () -> Unit) {
    OrchardCard(containerColor = OrchardTokens.status.progressContainer) {
        Text("Building", style = MaterialTheme.typography.titleMedium, color = OrchardTokens.status.progress)
        Text(
            dep.buildStep?.let { "Step: ${statusLabel(it)}" } ?: "Waiting for a builder",
            style = MaterialTheme.typography.bodyMedium,
            color = OrchardTokens.status.progress,
        )
        BuildProgress(Modifier.padding(vertical = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = onWatch, shapes = ButtonDefaults.shapes()) { Text("Watch build log") }
            OutlinedButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) { Text("Cancel") }
        }
    }
}

private data class Problem(val title: String, val detail: String?, val target: Int)

private fun problemsOf(dep: Deployment): List<Problem> = buildList {
    if (dep.buildStatus == "failed") {
        add(Problem("Last build failed", dep.buildError?.lineSequence()?.lastOrNull { it.isNotBlank() }, TAB_BUILDS))
    }
    if (!dep.applyError.isNullOrBlank()) add(Problem("Changes didn't apply", dep.applyError, TAB_SETTINGS))
    dep.warnings.forEach { w ->
        add(Problem(w.message ?: "Pod warning", w.podName?.takeLast(16), TAB_LOGS))
    }
}

@Composable
private fun ProblemsCard(problems: List<Problem>, onLogs: () -> Unit, onBuilds: () -> Unit) {
    OrchardCard(containerColor = OrchardTokens.status.failedContainer) {
        problems.take(4).forEach { p ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(Icons.Outlined.ErrorOutline, null, Modifier.size(20.dp), tint = OrchardTokens.status.failed)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.title, style = MaterialTheme.typography.titleSmall, color = OrchardTokens.status.failed)
                    p.detail?.let {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (problems.any { it.target == TAB_BUILDS }) {
                FilledTonalButton(onClick = onBuilds, shapes = ButtonDefaults.shapes()) { Text("Build log") }
            }
            FilledTonalButton(onClick = onLogs, shapes = ButtonDefaults.shapes()) { Text("Runtime logs") }
        }
    }
}

@Composable
private fun StatsGrid(stats: DeploymentStats?, dep: Deployment) {
    val tiles = listOf(
        Tile("CPU", formatNumber(stats?.cpuPercent, 0, "%"), "of request", stats?.cpuPercent, Icons.Outlined.Speed),
        Tile("Memory", formatNumber(stats?.memoryPercent, 0, "%"), "of request", stats?.memoryPercent, Icons.Outlined.Memory),
        Tile("Requests", formatNumber(stats?.httpRequestRate, 1, "/s"), "last minute", null, Icons.Outlined.SwapVert),
        Tile(
            "Errors", formatNumber(stats?.httpErrorRate, 1, "%"), "5xx responses", null, Icons.Outlined.Warning,
            alert = (stats?.httpErrorRate ?: 0.0) >= 1.0,
        ),
        Tile("Latency", formatNumber(stats?.httpAvgLatency, 0, " ms"), "average", null, Icons.Outlined.Timer),
        Tile("Restarts", "${stats?.restarts ?: dep.pods.sumOf { it.restartCount }}", "all pods", null, Icons.Outlined.Restore,
            alert = (stats?.restarts ?: 0) > 3),
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { MetricTile(it, Modifier.weight(1f)) }
            }
        }
    }
}

private data class Tile(
    val label: String,
    val value: String,
    val hint: String,
    val percent: Double?,
    val icon: ImageVector,
    val alert: Boolean = false,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MetricTile(tile: Tile, modifier: Modifier) {
    val s = OrchardTokens.status
    val accent: Color = when {
        tile.alert -> s.failed
        tile.percent != null && tile.percent >= 90 -> s.failed
        tile.percent != null && tile.percent >= 70 -> s.progress
        else -> MaterialTheme.colorScheme.primary
    }
    Column(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (tile.alert) s.failedContainer else MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(tile.icon, null, Modifier.size(16.dp), tint = accent)
            Spacer(Modifier.width(6.dp))
            Text(tile.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Text(tile.value, style = MaterialTheme.typography.headlineSmall, color = if (tile.alert) s.failed else MaterialTheme.colorScheme.onSurface)
        if (tile.percent != null) {
            Spacer(Modifier.height(6.dp))
            LinearWavyProgressIndicator(
                progress = { (tile.percent / 100.0).coerceIn(0.0, 1.0).toFloat() },
                color = accent,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Text(tile.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
@Suppress("unused")
private fun Dot(color: Color) = Box(Modifier.size(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
