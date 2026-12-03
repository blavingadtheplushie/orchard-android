package ink.blavingad.orchard.ui.screens.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ClearAll
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.StatusDot
import ink.blavingad.orchard.ui.clockTime
import ink.blavingad.orchard.ui.copyToClipboard
import ink.blavingad.orchard.ui.theme.MonoStyle
import ink.blavingad.orchard.ui.theme.OrchardTokens
import kotlinx.coroutines.launch

private enum class LevelFilter(val label: String) { ALL("All"), ERRORS("Errors"), WARNINGS("Warnings+") }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LogsTab(viewModel: AppDetailViewModel, active: Boolean) {
    val logs by viewModel.logs.collectAsStateWithLifecycle()
    val status by viewModel.logStatus.collectAsStateWithLifecycle()
    val paused by viewModel.logPaused.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Stream only while this tab is on screen.
    DisposableEffect(active) {
        if (active) viewModel.startLogs()
        onDispose { if (active) viewModel.stopLogs() }
    }

    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var level by rememberSaveable { mutableStateOf(LevelFilter.ALL) }
    var wrap by rememberSaveable { mutableStateOf(true) }

    val q = query.trim()
    val visible = remember(logs, q, level) {
        logs.filter { line ->
            (level == LevelFilter.ALL ||
                (level == LevelFilter.ERRORS && line.level == LogLevel.ERROR) ||
                (level == LevelFilter.WARNINGS && (line.level == LogLevel.ERROR || line.level == LogLevel.WARN))) &&
                (q.isEmpty() || line.text.contains(q, ignoreCase = true))
        }
    }
    val pods = remember(logs) { logs.mapNotNull { it.pod }.distinct() }

    val listState = rememberLazyListState()
    val atBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount == 0 || last >= info.totalItemsCount - 2
        }
    }
    var follow by remember { mutableStateOf(true) }
    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) follow = atBottom
    }
    LaunchedEffect(visible.size) {
        if (follow && visible.isNotEmpty()) listState.scrollToItem(visible.lastIndex)
    }

    Column(Modifier.fillMaxSize()) {
        // ---- toolbar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (searching) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Filter lines") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null) },
                    trailingIcon = {
                        IconButton(onClick = { query = ""; searching = false }) { Icon(Icons.Outlined.Close, "Close search") }
                    },
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                    modifier = Modifier.weight(1f).height(52.dp),
                )
            } else {
                LiveIndicator(status, paused, logs.size, Modifier.weight(1f).padding(start = 8.dp))
                IconButton(onClick = { searching = true }) { Icon(Icons.Outlined.Search, "Search logs") }
                IconButton(onClick = { viewModel.setPaused(!paused) }) {
                    Icon(if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, if (paused) "Resume" else "Pause")
                }
                IconToggleButton(checked = wrap, onCheckedChange = { wrap = it }) {
                    Icon(Icons.AutoMirrored.Outlined.WrapText, "Wrap lines")
                }
                IconButton(onClick = {
                    copyToClipboard(context, "Logs", visible.joinToString("\n") { it.text })
                }) { Icon(Icons.Outlined.ContentCopy, "Copy visible lines") }
                IconButton(onClick = viewModel::clearLogs) { Icon(Icons.Outlined.ClearAll, "Clear") }
            }
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            modifier = Modifier.padding(bottom = 6.dp),
        ) {
            items(LevelFilter.entries) { f ->
                FilterChip(selected = level == f, onClick = { level = f }, label = { Text(f.label) }, shape = CircleShape)
            }
            if (pods.size > 1) {
                item { Text("${pods.size} pods", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 10.dp, start = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }

        if (status == StreamStatus.ERROR) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(OrchardTokens.status.progressContainer)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    "Live tail isn't available. Showing the last lines.",
                    style = MaterialTheme.typography.bodySmall,
                    color = OrchardTokens.status.progress,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = viewModel::restartLogs) { Text("Retry") }
            }
        }

        // ---- console
        Box(
            Modifier
                .fillMaxSize()
                .padding(start = 8.dp, end = 8.dp, bottom = 8.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
        ) {
            if (visible.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Terminal,
                    title = when {
                        logs.isNotEmpty() -> "No line matches"
                        status == StreamStatus.CONNECTING -> "Connecting"
                        else -> "No logs yet"
                    },
                    subtitle = when {
                        logs.isNotEmpty() -> "Change the filter or search."
                        status == StreamStatus.CONNECTING -> "Attaching to every pod of this app."
                        else -> "Lines appear here as the app writes to stdout and stderr."
                    },
                    modifier = Modifier.align(Alignment.Center),
                )
            } else {
                val hScroll = rememberScrollState()
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (!wrap) Modifier.horizontalScroll(hScroll) else Modifier),
                    ) {
                        items(visible, key = { it.id }) { line ->
                            LogRow(line, wrap, showPod = pods.size > 1, highlight = q)
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = !follow && visible.isNotEmpty(),
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) {
                SmallExtendedFloatingActionButton(
                    onClick = {
                        follow = true
                        scope.launch { listState.animateScrollToItem(visible.lastIndex) }
                    },
                    icon = { Icon(Icons.Outlined.ArrowDownward, null) },
                    text = { Text("Latest") },
                )
            }
        }
    }
}

@Composable
private fun LiveIndicator(status: StreamStatus, paused: Boolean, count: Int, modifier: Modifier) {
    val (label, dot) = when {
        paused -> "Paused" to "stopped"
        status == StreamStatus.LIVE -> "Live" to "running"
        status == StreamStatus.CONNECTING -> "Connecting" to "pending"
        status == StreamStatus.ERROR -> "Snapshot" to "pending"
        status == StreamStatus.ENDED -> "Stream ended" to "stopped"
        else -> "Idle" to "stopped"
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = modifier) {
        StatusDot(dot, size = 8.dp)
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.width(6.dp))
        Text("$count lines", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun LogRow(line: LogLine, wrap: Boolean, showPod: Boolean, highlight: String) {
    val s = OrchardTokens.status
    val color = when (line.level) {
        LogLevel.ERROR -> s.failed
        LogLevel.WARN -> s.progress
        LogLevel.DEBUG -> MaterialTheme.colorScheme.outline
        LogLevel.INFO -> MaterialTheme.colorScheme.onSurface
    }
    val faint = MaterialTheme.colorScheme.onSurfaceVariant
    val hl = MaterialTheme.colorScheme.tertiaryContainer
    val text = buildAnnotatedString {
        clockTime(line.ts)?.let { withStyle(SpanStyle(color = faint)) { append(it); append("  ") } }
        if (showPod && line.pod != null) withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) {
            append(line.pod.takeLast(5)); append("  ")
        }
        if (highlight.isEmpty()) {
            withStyle(SpanStyle(color = color)) { append(line.text) }
        } else {
            var i = 0
            val lower = line.text.lowercase()
            val needle = highlight.lowercase()
            while (i < line.text.length) {
                val j = lower.indexOf(needle, i)
                if (j < 0) { withStyle(SpanStyle(color = color)) { append(line.text.substring(i)) }; break }
                withStyle(SpanStyle(color = color)) { append(line.text.substring(i, j)) }
                withStyle(SpanStyle(color = color, background = hl)) { append(line.text.substring(j, j + needle.length)) }
                i = j + needle.length
            }
        }
    }
    Text(
        text,
        style = MonoStyle,
        softWrap = wrap,
        maxLines = if (wrap) Int.MAX_VALUE else 1,
        overflow = if (wrap) TextOverflow.Clip else TextOverflow.Visible,
        modifier = Modifier.padding(vertical = 1.dp),
    )
}
