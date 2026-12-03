package ink.blavingad.orchard.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ink.blavingad.orchard.data.model.EnvVar
import java.util.concurrent.atomic.AtomicLong

private val rowIds = AtomicLong()

/**
 * One editable variable. [keptSecret] marks a secret whose value the server
 * didn't send: leaving it blank keeps the stored value.
 */
data class EnvRow(
    val id: Long = rowIds.incrementAndGet(),
    val key: String = "",
    val value: String = "",
    val secret: Boolean = false,
    val keptSecret: Boolean = false,
)

private val SECRET_HINT = Regex("(SECRET|TOKEN|PASSWORD|PASS|KEY|PRIVATE|CREDENTIAL|DSN|DATABASE_URL)", RegexOption.IGNORE_CASE)

fun looksSecret(key: String) = SECRET_HINT.containsMatchIn(key)

fun EnvVar.toRow() = EnvRow(key = key, value = value.orEmpty(), secret = secret, keptSecret = secret && value == null)

/** For `PUT /env`: a blank kept secret is sent as null, which keeps the stored value. */
fun List<EnvRow>.toEnvVars(): List<EnvVar> = filter { it.key.isNotBlank() }.map {
    EnvVar(
        key = it.key.trim(),
        value = if (it.keptSecret && it.value.isEmpty()) null else it.value,
        secret = it.secret,
    )
}

/** Parses `.env` text: comments, `export`, quotes. */
fun parseDotEnv(text: String): List<EnvRow> = text.lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains('=') }
    .map { line ->
        val l = line.removePrefix("export ").trim()
        val key = l.substringBefore('=').trim()
        var value = l.substringAfter('=').trim()
        if (value.length >= 2 && ((value.startsWith('"') && value.endsWith('"')) || (value.startsWith('\'') && value.endsWith('\'')))) {
            value = value.substring(1, value.length - 1)
        } else {
            value = value.substringBefore(" #")
        }
        EnvRow(key = key, value = value, secret = looksSecret(key))
    }
    .filter { it.key.matches(Regex("[A-Za-z_][A-Za-z0-9_.-]*")) }
    .toList()

@Composable
fun EnvEditor(rows: SnapshotStateList<EnvRow>, enabled: Boolean = true) {
    var pasting by remember { mutableStateOf(false) }
    Column(Modifier.animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (rows.isEmpty()) {
            Text(
                "No variables.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        rows.forEachIndexed { index, row ->
            EnvRowEditor(
                row = row,
                enabled = enabled,
                onChange = { rows[index] = it },
                onDelete = { rows.removeAt(index) },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { rows.add(EnvRow()) }, enabled = enabled) {
                Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Add variable")
            }
            TextButton(onClick = { pasting = true }, enabled = enabled) {
                Icon(Icons.Outlined.ContentPaste, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Paste .env")
            }
        }
    }

    if (pasting) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pasting = false },
            title = { Text("Paste .env") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Existing keys are replaced. Keys that look sensitive are marked secret.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        placeholder = { Text("KEY=value") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = parseDotEnv(text)
                    parsed.forEach { p ->
                        val i = rows.indexOfFirst { it.key == p.key }
                        if (i >= 0) rows[i] = rows[i].copy(value = p.value, keptSecret = false) else rows.add(p)
                    }
                    pasting = false
                }) { Text("Add ${parseDotEnv(text).size}") }
            },
            dismissButton = { TextButton(onClick = { pasting = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EnvRowEditor(row: EnvRow, enabled: Boolean, onChange: (EnvRow) -> Unit, onDelete: () -> Unit) {
    var reveal by remember(row.id) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = row.key,
                onValueChange = { k ->
                    val upper = k.replace(' ', '_')
                    onChange(row.copy(key = upper, secret = row.secret || (row.value.isEmpty() && looksSecret(upper))))
                },
                label = { Text("Key") },
                singleLine = true,
                enabled = enabled,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.weight(1f),
            )
            IconToggleButton(
                checked = row.secret,
                onCheckedChange = { onChange(row.copy(secret = it)) },
                enabled = enabled && !row.keptSecret,
            ) {
                Icon(if (row.secret) Icons.Outlined.Lock else Icons.Outlined.LockOpen, if (row.secret) "Secret" else "Not secret")
            }
            IconButton(onClick = onDelete, enabled = enabled) { Icon(Icons.Outlined.Delete, "Remove ${row.key}") }
        }
        OutlinedTextField(
            value = row.value,
            onValueChange = { onChange(row.copy(value = it)) },
            label = { Text("Value") },
            placeholder = if (row.keptSecret) ({ Text("Unchanged (secret)") }) else null,
            singleLine = true,
            enabled = enabled,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            visualTransformation = if (row.secret && !reveal) PasswordVisualTransformation() else VisualTransformation.None,
            trailingIcon = if (row.secret) {
                {
                    IconButton(onClick = { reveal = !reveal }) {
                        Icon(if (reveal) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (reveal) "Hide" else "Show")
                    }
                }
            } else null,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
