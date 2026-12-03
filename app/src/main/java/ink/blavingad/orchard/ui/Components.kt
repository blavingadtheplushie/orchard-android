package ink.blavingad.orchard.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ink.blavingad.orchard.ui.theme.OrchardTokens
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

// ------------------------------------------------------------------ status

/** Semantic status, mapped from Orchard's runtime, build, pod and db strings. */
enum class StatusKind { HEALTHY, PROGRESS, FAILED, STOPPED, UNKNOWN }

fun statusKind(status: String?): StatusKind = when (status?.lowercase()) {
    "running", "ready", "healthy", "success", "succeeded", "complete", "completed",
    "available", "live", "active", "cluster in healthy state" -> StatusKind.HEALTHY
    "stopped", "stopping", "paused", "scaled_to_zero", "hibernated", "cancelled", "canceled" -> StatusKind.STOPPED
    "pending", "building", "deploying", "queued", "scheduled", "in_progress", "provisioning",
    "scaling", "restarting", "starting", "creating", "terminating", "upgrading" -> StatusKind.PROGRESS
    "failed", "crashloopbackoff", "crashing", "error", "crashed", "unhealthy", "degraded" -> StatusKind.FAILED
    else -> StatusKind.UNKNOWN
}

fun statusLabel(status: String?): String = when (status?.lowercase()) {
    null, "", "none" -> "Unknown"
    "crashing" -> "Crash looping"
    "succeeded", "success" -> "Succeeded"
    "scheduled", "queued" -> "Queued"
    else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

data class StatusPalette(val fg: Color, val bg: Color)

@Composable
fun statusPalette(kind: StatusKind): StatusPalette {
    val s = OrchardTokens.status
    return when (kind) {
        StatusKind.HEALTHY -> StatusPalette(s.healthy, s.healthyContainer)
        StatusKind.PROGRESS -> StatusPalette(s.progress, s.progressContainer)
        StatusKind.FAILED -> StatusPalette(s.failed, s.failedContainer)
        StatusKind.STOPPED -> StatusPalette(s.idle, s.idleContainer)
        StatusKind.UNKNOWN -> StatusPalette(s.idle, s.idleContainer)
    }
}

/** Solid dot; it breathes while something is in progress. */
@Composable
fun StatusDot(status: String?, modifier: Modifier = Modifier, size: Dp = 10.dp) {
    val kind = statusKind(status)
    val color = statusPalette(kind).fg
    val pulse = if (kind == StatusKind.PROGRESS) {
        val t = rememberInfiniteTransition(label = "pulse")
        t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "a").value
    } else 1f
    Box(
        modifier
            .size(size)
            .graphicsLayer { alpha = pulse }
            .clip(CircleShape)
            .background(color),
    )
}

/** Status pill: tinted container, dot + words. Status is never colour alone. */
@Composable
fun StatusBadge(status: String?, modifier: Modifier = Modifier, label: String = statusLabel(status)) {
    val palette = statusPalette(statusKind(status))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(CircleShape)
            .background(palette.bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        StatusDot(status, size = 7.dp)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.fg, maxLines = 1)
    }
}

/** Small neutral tag, e.g. "Live", "Secret", a trigger type. */
@Composable
fun Tag(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    icon: ImageVector? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(container)
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, tint = color, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(text, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

// ------------------------------------------------------------------ identity

private val glyphShapes = listOf(
    MaterialShapes.Cookie9Sided, MaterialShapes.Cookie7Sided, MaterialShapes.Clover4Leaf,
    MaterialShapes.Sunny, MaterialShapes.Cookie6Sided, MaterialShapes.Flower,
    MaterialShapes.SoftBurst, MaterialShapes.Pentagon, MaterialShapes.Gem,
)

// Identity colours never use red: red means broken.
private val glyphColors = listOf(
    Color(0xFF3F6AD8) to Color(0xFFDCE4FF),
    Color(0xFF1F8A70) to Color(0xFFCFF3E6),
    Color(0xFF8A4FD1) to Color(0xFFEBDDFF),
    Color(0xFFB86E00) to Color(0xFFFFE3BF),
    Color(0xFF0E7C9B) to Color(0xFFCDEEF7),
    Color(0xFF5D7A1F) to Color(0xFFE2F0C6),
    Color(0xFFB3478F) to Color(0xFFFFD9F0),
)

fun initials(name: String): String {
    val parts = name.split('-', '_', ' ', '.').filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}"
        name.length >= 2 -> name.take(2)
        else -> name.ifBlank { "?" }
    }.uppercase(Locale.ROOT)
}

/** A stable, expressive glyph for an app/project: a Material shape + initials. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EntityGlyph(name: String, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val h = abs(name.hashCode())
    val shape = glyphShapes[h % glyphShapes.size].toShape()
    val (fg, bg) = glyphColors[(h / 7) % glyphColors.size]
    val dark = MaterialTheme.colorScheme.surface.let { (it.red + it.green + it.blue) / 3f < 0.5f }
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(if (dark) fg.copy(alpha = 0.32f) else bg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            initials(name),
            color = if (dark) bg else fg,
            style = MaterialTheme.typography.labelLarge,
            fontSize = (size.value * 0.32f).sp,
        )
    }
}

// ------------------------------------------------------------------ surfaces

/** Flat card: tonal surface, soft corners, springy press. */
@Composable
fun OrchardCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentPadding: Dp = 18.dp,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(24.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.97f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "press",
    )
    Column(
        modifier
            .fillMaxWidth()
            .scale(scale)
            .clip(shape)
            .background(containerColor)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), onClick = onClick)
                else Modifier
            )
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke(this)
    }
}

/** Label on the left, value on the right; optional one-tap copy. */
@Composable
fun InfoRow(
    label: String,
    value: String,
    monospace: Boolean = false,
    copyable: Boolean = false,
) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(116.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = if (monospace) FontFamily.Monospace else null,
            modifier = Modifier.weight(1f),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        if (copyable) {
            IconButton(onClick = { copyToClipboard(context, label, value) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Outlined.ContentCopy, "Copy $label", modifier = Modifier.size(16.dp))
            }
        }
    }
}

fun copyToClipboard(context: Context, label: String, value: String, toast: Boolean = true) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, value))
    if (toast && android.os.Build.VERSION.SDK_INT < 33) {
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }
}

// ------------------------------------------------------------------ states

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(MaterialShapes.Cookie9Sided.toShape())
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
            }
            Spacer(Modifier.height(18.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(18.dp))
                Button(onClick = onAction, shapes = ButtonDefaults.shapes()) { Text(actionLabel) }
            }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(88.dp)
                    .clip(MaterialShapes.Cookie7Sided.toShape())
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.CloudOff, null, tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.size(38.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                message,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(onClick = onRetry, shapes = ButtonDefaults.shapes()) { Text("Try again") }
        }
    }
}

@Composable
fun LoadingState(modifier: Modifier = Modifier, label: String? = null) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LoadingIndicator(Modifier.size(64.dp))
            if (label != null) {
                Spacer(Modifier.height(12.dp))
                Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun BuildProgress(modifier: Modifier = Modifier) {
    LinearWavyProgressIndicator(
        modifier = modifier.fillMaxWidth(),
        color = OrchardTokens.status.progress,
        trackColor = OrchardTokens.status.progressContainer,
    )
}

// ------------------------------------------------------------------ dialogs

/**
 * Confirmation dialog. With [requireText], the confirm button stays disabled
 * until the person types it (used for deletes).
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
    requireText: String? = null,
    icon: ImageVector? = null,
) {
    var typed by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = icon?.let { { Icon(it, null) } },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(text)
                if (requireText != null) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        singleLine = true,
                        label = { Text("Type $requireText to confirm") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = requireText == null || typed.trim() == requireText,
                colors = if (destructive) ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ) else ButtonDefaults.buttonColors(),
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ------------------------------------------------------------------ charts

/**
 * Minimal area/line chart: smooth stroke over a soft gradient. Points are
 * (x, y) in any unit; the chart scales to fit.
 */
@Composable
fun LineChart(
    xs: List<Double>,
    ys: List<Double>,
    color: Color,
    modifier: Modifier = Modifier,
    minY: Double = 0.0,
    secondary: Pair<List<Double>, Color>? = null,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    Canvas(modifier) {
        if (xs.size < 2) return@Canvas
        val allY = ys + (secondary?.first ?: emptyList())
        val maxY = max(allY.maxOrNull() ?: 1.0, minY + 1e-9)
        val minX = xs.first()
        val spanX = (xs.last() - minX).takeIf { it > 0 } ?: 1.0
        val spanY = (maxY - minY) * 1.12
        fun px(x: Double) = ((x - minX) / spanX * size.width).toFloat()
        fun py(y: Double) = (size.height - ((y - minY) / spanY * size.height)).toFloat()

        for (i in 1..3) {
            val y = size.height * i / 4f
            drawLine(grid, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }

        fun pathFor(values: List<Double>): Path = Path().apply {
            values.forEachIndexed { i, v ->
                val x = px(xs[i]); val y = py(v)
                if (i == 0) moveTo(x, y) else {
                    val prevX = px(xs[i - 1]); val prevY = py(values[i - 1])
                    val midX = (prevX + x) / 2f
                    cubicTo(midX, prevY, midX, y, x, y)
                }
            }
        }

        secondary?.let { (vals, c) ->
            if (vals.size == xs.size) {
                drawPath(pathFor(vals), c, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        val line = pathFor(ys)
        val area = Path().apply {
            addPath(line)
            lineTo(px(xs.last()), size.height)
            lineTo(px(xs.first()), size.height)
            close()
        }
        drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), color.copy(alpha = 0.02f))))
        drawPath(line, color, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ------------------------------------------------------------------ formatting

fun parseInstant(iso: String?): Instant? {
    if (iso.isNullOrBlank()) return null
    return runCatching { Instant.parse(iso) }.getOrNull()
        ?: runCatching { LocalDateTime.parse(iso.removeSuffix("Z")).atZone(ZoneId.of("UTC")).toInstant() }.getOrNull()
}

/** "3 min ago" style relative time from an ISO string. */
fun relativeTime(iso: String?): String? {
    val t = parseInstant(iso) ?: return null
    val secs = Duration.between(t, Instant.now()).seconds
    return when {
        secs < 45 -> "just now"
        secs < 3600 -> "${secs / 60} min ago"
        secs < 86_400 -> "${secs / 3600} h ago"
        secs < 7 * 86_400 -> "${secs / 86_400} d ago"
        else -> DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).withZone(ZoneId.systemDefault()).format(t)
    }
}

fun clockTime(iso: String?): String? {
    val t = parseInstant(iso) ?: return null
    return DateTimeFormatter.ofPattern("HH:mm:ss").withZone(ZoneId.systemDefault()).format(t)
}

fun formatDuration(ms: Long?): String? {
    if (ms == null || ms < 0) return null
    val s = ms / 1000
    return when {
        s < 60 -> "${s}s"
        s < 3600 -> "${s / 60}m ${s % 60}s"
        else -> "${s / 3600}h ${(s % 3600) / 60}m"
    }
}

fun durationBetween(startIso: String?, endIso: String?): String? {
    val a = parseInstant(startIso) ?: return null
    val b = parseInstant(endIso) ?: Instant.now()
    return formatDuration(Duration.between(a, b).toMillis())
}

fun formatBytes(bytes: Long?): String {
    if (bytes == null) return "—"
    val b = bytes.toDouble()
    return when {
        b >= 1024.0 * 1024 * 1024 -> String.format(Locale.ROOT, "%.1f GB", b / (1024 * 1024 * 1024))
        b >= 1024.0 * 1024 -> String.format(Locale.ROOT, "%.0f MB", b / (1024 * 1024))
        b >= 1024.0 -> String.format(Locale.ROOT, "%.0f KB", b / 1024)
        else -> "$bytes B"
    }
}

fun formatNumber(v: Double?, digits: Int = 1, suffix: String = ""): String =
    if (v == null || v.isNaN()) "—" else String.format(Locale.ROOT, "%.${digits}f", v) + suffix

fun shortSha(sha: String?): String? = sha?.take(7)

fun repoShortName(repo: String?): String? =
    repo?.removePrefix("https://github.com/")?.removeSuffix(".git")?.trimEnd('/')
