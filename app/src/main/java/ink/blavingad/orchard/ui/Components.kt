package ink.blavingad.orchard.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Semantic status of a deployment or build, mapped from Orchard's raw strings. */
enum class StatusKind { RUNNING, STOPPED, BUILDING, FAILED, UNKNOWN }

fun statusKind(status: String?): StatusKind = when (status?.lowercase()) {
    "running", "live", "healthy", "success", "succeeded", "complete", "completed", "available" -> StatusKind.RUNNING
    "stopped", "stopping", "paused", "scaled_to_zero" -> StatusKind.STOPPED
    "pending", "building", "deploying", "queued", "in_progress", "active", "provisioning" -> StatusKind.BUILDING
    "failed", "crashloopbackoff", "error", "crashed", "cancelled", "canceled" -> StatusKind.FAILED
    else -> StatusKind.UNKNOWN
}

@Composable
fun statusColor(kind: StatusKind): Color = when (kind) {
    StatusKind.RUNNING -> Color(0xFF2E7D32)
    StatusKind.STOPPED -> MaterialTheme.colorScheme.outline
    StatusKind.BUILDING -> Color(0xFFFFA000)
    StatusKind.FAILED -> MaterialTheme.colorScheme.error
    StatusKind.UNKNOWN -> MaterialTheme.colorScheme.outlineVariant
}

fun statusIcon(kind: StatusKind): ImageVector = when (kind) {
    StatusKind.RUNNING -> Icons.Outlined.CheckCircle
    StatusKind.STOPPED -> Icons.Outlined.PauseCircle
    StatusKind.BUILDING -> Icons.Outlined.Sync
    StatusKind.FAILED -> Icons.Outlined.ErrorOutline
    StatusKind.UNKNOWN -> Icons.Outlined.HourglassTop
}

/**
 * Expressive status chip: a soft pill with the status icon and label,
 * tinted with the status color. Replaces the old flat StatusDot.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun StatusChip(status: String?, modifier: Modifier = Modifier) {
    val kind = statusKind(status)
    val color = statusColor(kind)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            statusIcon(kind),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            (status ?: "unknown").replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

/** Small pulsing dot for inline status indicators (kept for dense rows). */
@Composable
fun StatusDot(status: String?, modifier: Modifier = Modifier) {
    val kind = statusKind(status)
    Box(
        modifier = modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(statusColor(kind)),
    )
}

/** Section header used across screens: small, primary-tinted, expressive. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

/** Expressive card used across screens: large soft shape, low container. */
@Composable
fun ExpressiveCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    elevation: CardElevation = CardDefaults.cardElevation(),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) { content() }
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = containerColor),
            elevation = elevation,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) { content() }
        }
    }
}

/** Key/value row for detail views. */
@Composable
fun InfoRow(label: String, value: String, monospace: Boolean = false) {
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            style = if (monospace) MaterialTheme.typography.bodySmall
            else MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) androidx.compose.ui.text.font.FontFamily.Monospace else null,
        )
    }
}
