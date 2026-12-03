package ink.blavingad.orchard.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.model.ActiveBuild
import ink.blavingad.orchard.data.model.RecentBuild
import ink.blavingad.orchard.data.remote.ApiFactory
import ink.blavingad.orchard.data.remote.friendly
import ink.blavingad.orchard.ui.BuildProgress
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.EntityGlyph
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.OrchardViewModel
import ink.blavingad.orchard.ui.SectionHeader
import ink.blavingad.orchard.ui.StatusDot
import ink.blavingad.orchard.ui.Tag
import ink.blavingad.orchard.ui.durationBetween
import ink.blavingad.orchard.ui.parseInstant
import ink.blavingad.orchard.ui.relativeTime
import ink.blavingad.orchard.ui.shortSha
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class ActivityUi(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val error: String? = null,
    val active: List<ActiveBuild> = emptyList(),
    val recent: List<RecentBuild> = emptyList(),
)

@HiltViewModel
class ActivityViewModel @Inject constructor(private val apiFactory: ApiFactory) : OrchardViewModel() {
    private val _state = MutableStateFlow(ActivityUi())
    val state: StateFlow<ActivityUi> = _state

    init { load() }

    fun load(refresh: Boolean = false, quiet: Boolean = false) {
        if (refresh) _state.value = _state.value.copy(refreshing = true)
        viewModelScope.launch {
            try {
                val r = apiFactory.api().recentBuilds()
                _state.value = ActivityUi(
                    loading = false,
                    active = r.active,
                    recent = r.recent.sortedByDescending { it.buildCompletedAt ?: it.createdAt },
                )
            } catch (e: Exception) {
                if (!quiet || _state.value.recent.isEmpty()) {
                    _state.value = _state.value.copy(loading = false, refreshing = false, error = e.friendly())
                } else {
                    _state.value = _state.value.copy(refreshing = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ActivityScreen(onOpenApp: (String) -> Unit, viewModel: ActivityViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(state.active.isNotEmpty()) {
        while (true) {
            delay(if (state.active.isNotEmpty()) 5_000 else 20_000)
            viewModel.load(quiet = true)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { LargeFlexibleTopAppBar(title = { Text("Activity") }, subtitle = { Text("Builds and releases across your apps") }) },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = { viewModel.load(refresh = true) },
            modifier = Modifier.padding(padding).fillMaxSize(),
        ) {
            when {
                state.loading -> LoadingState(label = "Loading activity")
                state.error != null && state.recent.isEmpty() && state.active.isEmpty() ->
                    ErrorState(state.error.orEmpty(), onRetry = { viewModel.load() })
                state.recent.isEmpty() && state.active.isEmpty() -> EmptyState(
                    Icons.Outlined.History,
                    "Nothing yet",
                    "Builds and deploys show up here as they happen.",
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (state.active.isNotEmpty()) {
                        item(key = "active-h") { SectionHeader("Building now · ${state.active.size}") }
                        items(state.active, key = { "a" + it.id }) { b -> ActiveRow(b) { onOpenApp(b.id) } }
                    }
                    val groups = state.recent.groupBy { dayLabel(it.buildCompletedAt ?: it.createdAt) }
                    groups.forEach { (day, builds) ->
                        item(key = "h-$day") { SectionHeader(day) }
                        items(builds, key = { "r" + it.id }) { b ->
                            RecentRow(b) { b.deployment?.id?.let(onOpenApp) }
                        }
                    }
                }
            }
        }
    }
}

private fun dayLabel(iso: String?): String {
    val instant = parseInstant(iso) ?: return "Earlier"
    val day = instant.atZone(ZoneId.systemDefault()).toLocalDate()
    val today = LocalDate.now()
    return when {
        day == today -> "Today"
        day == today.minusDays(1) -> "Yesterday"
        day.isAfter(today.minusDays(7)) -> day.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }
        else -> "${day.dayOfMonth} ${day.month.name.lowercase().replaceFirstChar { it.uppercase() }.take(3)}"
    }
}

@Composable
private fun ActiveRow(b: ActiveBuild, onClick: () -> Unit) {
    OrchardCard(onClick = onClick, containerColor = MaterialTheme.colorScheme.secondaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EntityGlyph(b.label, size = 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(b.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    listOfNotNull(b.project?.name, b.buildStep ?: b.buildStatus, b.buildStartedAt?.let { "started ${relativeTime(it)}" })
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        BuildProgress(Modifier.fillMaxWidth())
    }
}

@Composable
private fun RecentRow(b: RecentBuild, onClick: () -> Unit) {
    val dep = b.deployment
    OrchardCard(onClick = onClick, contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusDot(if (b.buildCompletedAt != null || b.isActive) "running" else "stopped")
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        dep?.label ?: "Deleted app",
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (b.isActive) {
                        Spacer(Modifier.width(8.dp))
                        Tag("Live")
                    }
                }
                Text(
                    b.commitMessage?.lineSequence()?.firstOrNull()
                        ?: dep?.image?.substringAfterLast('/')
                        ?: "Deploy",
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        dep?.project?.name,
                        shortSha(b.commitSha),
                        b.branch,
                        b.triggerType?.replace('_', ' ')?.lowercase(),
                        durationBetween(b.buildStartedAt, b.buildCompletedAt),
                        relativeTime(b.buildCompletedAt ?: b.createdAt),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
