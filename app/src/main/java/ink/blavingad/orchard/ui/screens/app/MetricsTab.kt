package ink.blavingad.orchard.ui.screens.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ink.blavingad.orchard.data.model.SeriesPoint
import ink.blavingad.orchard.ui.EmptyState
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LineChart
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.OrchardCard
import ink.blavingad.orchard.ui.formatNumber
import ink.blavingad.orchard.ui.theme.OrchardTokens

private val RANGES = listOf(1 to "1h", 6 to "6h", 24 to "24h", 168 to "7d")

@Composable
fun MetricsTab(viewModel: AppDetailViewModel, active: Boolean) {
    val metrics by viewModel.metrics.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(active) {
        if (active) {
            viewModel.loadMetrics()
            while (true) {
                kotlinx.coroutines.delay(60_000)
                viewModel.loadMetrics()
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "range") {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                RANGES.forEachIndexed { i, (hours, label) ->
                    SegmentedButton(
                        selected = metrics.hours == hours,
                        onClick = { viewModel.loadMetrics(hours) },
                        shape = SegmentedButtonDefaults.itemShape(i, RANGES.size),
                    ) { Text(label) }
                }
            }
        }
        val data = metrics.data?.data
        when {
            metrics.loading && data == null -> item(key = "loading") { LoadingState(label = "Loading metrics") }
            metrics.error != null && data == null -> item(key = "error") {
                ErrorState(metrics.error.orEmpty(), onRetry = { viewModel.loadMetrics() })
            }
            data == null || (data.cpu.isEmpty() && data.mem.isEmpty()) -> item(key = "empty") {
                EmptyState(
                    Icons.Outlined.Insights,
                    "No metrics yet",
                    "Usage appears here a few minutes after the app's pods start.",
                )
            }
            else -> {
                val cpuReq = state.deployment?.cpuRequestMilli
                val memReqMb = state.deployment?.memoryRequestBytes?.let { it / (1024.0 * 1024.0) }
                item(key = "cpu") {
                    ChartCard(
                        title = "CPU",
                        icon = Icons.Outlined.Speed,
                        series = data.cpu,
                        unit = "m",
                        digits = 0,
                        color = MaterialTheme.colorScheme.primary,
                        limit = cpuReq?.toDouble(),
                        limitLabel = cpuReq?.let { "request ${it}m" },
                    )
                }
                item(key = "mem") {
                    ChartCard(
                        title = "Memory",
                        icon = Icons.Outlined.Memory,
                        series = data.mem,
                        unit = " MB",
                        digits = 0,
                        color = MaterialTheme.colorScheme.tertiary,
                        limit = memReqMb,
                        limitLabel = memReqMb?.let { "request ${formatNumber(it, 0)} MB" },
                    )
                }
                item(key = "net") {
                    ChartCard(
                        title = "Network",
                        icon = Icons.Outlined.NetworkCheck,
                        series = data.rx,
                        unit = " KB/s",
                        digits = 1,
                        color = OrchardTokens.status.info,
                        secondary = data.tx,
                        secondaryColor = OrchardTokens.status.healthy,
                        legend = "in" to "out",
                    )
                }
            }
        }
    }
}

@Composable
private fun ChartCard(
    title: String,
    icon: ImageVector,
    series: List<SeriesPoint>,
    unit: String,
    digits: Int,
    color: Color,
    limit: Double? = null,
    limitLabel: String? = null,
    secondary: List<SeriesPoint>? = null,
    secondaryColor: Color = Color.Unspecified,
    legend: Pair<String, String>? = null,
) {
    val current = series.lastOrNull()?.y
    val peak = series.maxOfOrNull { it.y }
    val avg = series.takeIf { it.isNotEmpty() }?.map { it.y }?.average()
    OrchardCard {
        CardTitle(title, icon)
        Row(verticalAlignment = Alignment.Bottom) {
            androidx.compose.material3.Text(
                formatNumber(current, digits, unit),
                style = MaterialTheme.typography.headlineMedium,
            )
            Spacer(Modifier.width(12.dp))
            androidx.compose.material3.Text(
                "avg ${formatNumber(avg, digits)} · peak ${formatNumber(peak, digits)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
        val xs = series.map { it.x }
        val sec = secondary?.takeIf { it.size == series.size }?.map { it.y }
        LineChart(
            xs = xs,
            ys = series.map { it.y },
            color = color,
            secondary = sec?.let { it to secondaryColor },
            modifier = Modifier.fillMaxWidth().height(140.dp).padding(top = 6.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (legend != null) {
                LegendDot(color); Text(" ${legend.first}  ", style = MaterialTheme.typography.labelSmall)
                if (sec != null) { LegendDot(secondaryColor); Text(" ${legend.second}", style = MaterialTheme.typography.labelSmall) }
            }
            if (limitLabel != null && limit != null && peak != null) {
                val pct = peak / limit * 100
                Text(
                    "Peak is ${formatNumber(pct, 0)}% of the $limitLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pct > 90) OrchardTokens.status.failed else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color) {
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
}
