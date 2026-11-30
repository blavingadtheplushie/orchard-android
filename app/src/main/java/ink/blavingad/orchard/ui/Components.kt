package ink.blavingad.orchard.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.PauseCircle
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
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
    StatusKind.BUILDING -> Color(0xFFB06000)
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

/** Status pill: soft tinted background, icon + label. */
@Composable
fun StatusChip(status: String?, modifier: Modifier = Modifier) {
    val kind = statusKind(status)
    val color = statusColor(kind)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(statusIcon(kind), contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        Text(
            (status ?: "unknown").replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

/** Small solid dot for dense rows. */
@Composable
fun StatusDot(status: String?, modifier: Modifier = Modifier) {
    val kind = statusKind(status)
    Box(
        modifier = modifier
            .size(9.dp)
            .clip(CircleShape)
            .background(statusColor(kind)),
    )
}

/** Overline section header (hcb-material style): small caps, spaced letters. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        letterSpacing = androidx.compose.ui.unit.TextUnit(1.4f, androidx.compose.ui.unit.TextUnitType.Sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 14.dp, bottom = 4.dp),
    )
}

/**
 * Flat bordered card (hcb-material style): 1px outline, no elevation,
 * 20dp corners, generous padding.
 */
@Composable
fun OrchardCard(
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)
    val base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(containerColor, shape)
        .then(
            if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        )
        .padding(18.dp)
    Column(base, verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
}

/** Label on the left, value on the right, one line each. */
@Composable
fun InfoRow(label: String, value: String, monospace: Boolean = false) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(110.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else null,
            modifier = Modifier.weight(1f),
        )
    }
}

/** Polished empty state (BetterAttend style): icon in soft circle + title + hint. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

/** Centered error state with retry. */
@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                Icons.Outlined.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(12.dp))
            Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

/** Centered expressive loading. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LoadingState(modifier: Modifier = Modifier, label: String = "Loading…") {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LoadingIndicator()
            Spacer(Modifier.height(14.dp))
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Wavy progress line used for in-flight builds. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BuildProgress(modifier: Modifier = Modifier) {
    LinearWavyProgressIndicator(
        modifier = modifier.fillMaxWidth(),
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

/** "3 min ago" style relative time from an ISO string. */
fun relativeTime(iso: String?): String? {
    if (iso.isNullOrBlank()) return null
    return try {
        val t = java.time.Instant.parse(iso)
        val d = java.time.Duration.between(t, java.time.Instant.now())
        val mins = d.toMinutes()
        when {
            mins < 1 -> "just now"
            mins < 60 -> "$mins min ago"
            mins < 60 * 24 -> "${mins / 60} h ago"
            else -> "${mins / (60 * 24)} d ago"
        }
    } catch (e: Exception) { null }
}
