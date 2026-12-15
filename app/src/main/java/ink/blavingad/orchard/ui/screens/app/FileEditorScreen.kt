package ink.blavingad.orchard.ui.screens.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.automirrored.outlined.WrapText
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString

import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ink.blavingad.orchard.ui.theme.MonoStyle

/** Full-screen Material 3 Expressive editor. Read-only and truncated files stay read-only. */
@Composable
fun FileEditorScreen(
    path: String,
    content: String,
    binary: Boolean,
    truncated: Boolean,
    writable: Boolean,
    saving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    val name = path.substringAfterLast('/')
    val canEdit = writable && !binary && !truncated
    var edited by rememberSaveable(path) { mutableStateOf(content) }
    var selectionStart by rememberSaveable(path) { mutableIntStateOf(0) }
    var selectionEnd by rememberSaveable(path) { mutableIntStateOf(0) }
    var value by remember(path) {
        mutableStateOf(TextFieldValue(content, TextRange(selectionStart, selectionEnd)))
    }
    val history = remember(path) { EditorHistory(content) }
    var canUndo by remember(path) { mutableStateOf(false) }
    var canRedo by remember(path) { mutableStateOf(false) }
    var wrap by rememberSaveable(path) { mutableStateOf(true) }
    var searchOpen by rememberSaveable(path) { mutableStateOf(false) }
    var query by rememberSaveable(path) { mutableStateOf("") }
    var matchIndex by rememberSaveable(path) { mutableIntStateOf(0) }
    var searchTargetLine by remember(path) { mutableIntStateOf(-1) }
    var confirmClose by remember { mutableStateOf(false) }
    val dirty = edited != content
    val matches = remember(edited, query) { findEditorMatches(edited, query) }
    val lineStarts = remember(edited) { editorLineStarts(edited) }
    val cursor = value.selection.min.coerceIn(0, edited.length)
    val line = lineStarts.binarySearch(cursor).let { if (it >= 0) it else -it - 2 }.coerceAtLeast(0)
    val column = cursor - lineStarts[line] + 1
    val searchFocus = remember { FocusRequester() }
    val verticalScroll = rememberScrollState()
    val horizontalScroll = rememberScrollState()
    val density = LocalDensity.current
    val searchLineHeight = 22.sp

    fun change(next: TextFieldValue) {
        value = next
        selectionStart = next.selection.start
        selectionEnd = next.selection.end
        if (next.text != edited) {
            edited = next.text
            history.update(next.text)
            canUndo = history.canUndo
            canRedo = history.canRedo
        }
    }

    fun restore(next: String?) {
        if (next == null) return
        val nextCursor = next.length
        value = TextFieldValue(next, TextRange(nextCursor))
        edited = next
        selectionStart = nextCursor
        selectionEnd = nextCursor
        canUndo = history.canUndo
        canRedo = history.canRedo
    }

    fun requestClose() {
        if (saving) return
        if (dirty) confirmClose = true else onDismiss()
    }

    fun goToMatch(index: Int) {
        if (matches.isEmpty()) return
        val wrapped = (index + matches.size) % matches.size
        matchIndex = wrapped
        val match = matches[wrapped]
        value = value.copy(selection = TextRange(match.first, match.last + 1))
        selectionStart = match.first
        selectionEnd = match.last + 1
        val targetLine = lineStarts.binarySearch(match.first).let { if (it >= 0) it else -it - 2 }.coerceAtLeast(0)
        // Keep the selected match in view without stealing focus from the search field.
        searchTargetLine = targetLine
    }

    LaunchedEffect(searchTargetLine) {
        if (searchTargetLine >= 0 && searchOpen && matches.isNotEmpty()) {
            val targetY = with(density) { (searchTargetLine * searchLineHeight.toPx()).toInt() }
            verticalScroll.animateScrollTo((targetY - 160).coerceIn(0, verticalScroll.maxValue))
        }
    }
    LaunchedEffect(searchOpen) {
        if (searchOpen) searchFocus.requestFocus()
    }
    LaunchedEffect(query, matches.size) {
        if (matches.isNotEmpty()) goToMatch(matchIndex.coerceIn(0, matches.lastIndex))
        else matchIndex = 0
    }

    BackHandler(enabled = !saving, onBack = ::requestClose)

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        path.substringBeforeLast('/', "").ifEmpty { "/" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = ::requestClose, enabled = !saving) {
                    Icon(Icons.Outlined.Close, "Close editor")
                }
            }

            Spacer(Modifier.height(12.dp))
            Surface(
                color = if (dirty) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = if (dirty) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (canEdit) Icons.Outlined.Edit else Icons.Outlined.Description,
                        null,
                        Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when {
                            saving -> "Saving…"
                            binary -> "Binary file"
                            truncated -> "Preview only"
                            !writable -> "Read only"
                            dirty -> "Modified"
                            else -> "Ready to edit"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        name.substringAfterLast('.', "").ifEmpty { "text" }.uppercase().take(8),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }

            AnimatedVisibility(visible = searchOpen) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; matchIndex = 0 },
                        modifier = Modifier.weight(1f).focusRequester(searchFocus),
                        placeholder = { Text("Find in file") },
                        leadingIcon = { Icon(Icons.Outlined.Search, null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) {
                                Text(
                                    if (matches.isEmpty()) "0/0" else "${matchIndex + 1}/${matches.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        },
                        singleLine = true,
                        shape = MaterialTheme.shapes.large,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    )
                    IconButton(onClick = { goToMatch(matchIndex - 1) }, enabled = matches.isNotEmpty()) {
                        Icon(Icons.Outlined.KeyboardArrowUp, "Previous match")
                    }
                    IconButton(onClick = { goToMatch(matchIndex + 1) }, enabled = matches.isNotEmpty()) {
                        Icon(Icons.Outlined.KeyboardArrowDown, "Next match")
                    }
                }
            }

            if (binary || truncated) {
                Text(
                    if (binary) "Download this file to open it in another app."
                    else "Only the first part of this large file is shown. Editing is disabled to avoid overwriting the rest.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                )
            } else Spacer(Modifier.height(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                modifier = Modifier.fillMaxWidth().weight(1f),
            ) {
                if (binary) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text("No text preview available", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    val activeLineColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                    val searchColor = MaterialTheme.colorScheme.tertiaryContainer
                    val searchContentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    val activeSearchColor = MaterialTheme.colorScheme.primaryContainer
                    val activeSearchContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    val transformation = remember(edited, line, matches, matchIndex, activeLineColor, searchColor, activeSearchColor) {
                        editorVisualTransformation(
                            text = edited,
                            lineStarts = lineStarts,
                            activeLine = line,
                            matches = matches,
                            activeMatch = matchIndex,
                            activeLineColor = activeLineColor,
                            searchColor = searchColor,
                            searchContentColor = searchContentColor,
                            activeSearchColor = activeSearchColor,
                            activeSearchContentColor = activeSearchContentColor,
                        )
                    }
                    BasicTextField(
                        value = value,
                        onValueChange = ::change,
                        readOnly = !canEdit || saving,
                        textStyle = MonoStyle.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            lineHeight = 22.sp,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = transformation,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.None,
                            autoCorrectEnabled = false,
                            keyboardType = KeyboardType.Ascii,
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .onPreviewKeyEvent { event ->
                                if (event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.Z) {
                                    if (event.isShiftPressed) restore(history.redo()) else restore(history.undo())
                                    true
                                } else false
                            }
                            .verticalScroll(verticalScroll)
                            .then(if (!wrap) Modifier.horizontalScroll(horizontalScroll) else Modifier)
                            .padding(vertical = 16.dp),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier.align(Alignment.CenterHorizontally),
                content = {
                    IconButton(onClick = { restore(history.undo()) }, enabled = canUndo && canEdit && !saving) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, "Undo")
                    }
                    IconButton(onClick = { restore(history.redo()) }, enabled = canRedo && canEdit && !saving) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, "Redo")
                    }
                    IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) query = "" }) {
                        Icon(Icons.Outlined.Search, "Search")
                    }
                    FilledTonalIconToggleButton(
                        checked = wrap,
                        onCheckedChange = { wrap = it },
                        shapes = IconButtonDefaults.toggleableShapes(),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.WrapText, if (wrap) "Disable word wrap" else "Enable word wrap")
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Ln ${line + 1}:$column",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 12.dp),
                    )
                },
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { onSave(edited) },
                enabled = canEdit && dirty && !saving,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                else Icon(Icons.Outlined.Check, null)
                Spacer(Modifier.width(8.dp))
                Text(if (saving) "Saving…" else "Save")
            }
            Spacer(Modifier.height(12.dp))
        }
    }
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits to $name haven't been saved.") },
            confirmButton = {
                TextButton(onClick = { confirmClose = false; onDismiss() }) { Text("Discard") }
            },
            dismissButton = { TextButton(onClick = { confirmClose = false }) { Text("Keep editing") } },
        )
    }
}

private fun editorVisualTransformation(
    text: String,
    lineStarts: List<Int>,
    activeLine: Int,
    matches: List<IntRange>,
    activeMatch: Int,
    activeLineColor: Color,
    searchColor: Color,
    searchContentColor: Color,
    activeSearchColor: Color,
    activeSearchContentColor: Color,
): VisualTransformation = VisualTransformation { original ->
    val gutterWidth = lineStarts.size.toString().length.coerceAtLeast(2)
    val offsets = IntArray(text.length + 1)
    val output = buildAnnotatedString {
        lineStarts.forEachIndexed { index, start ->
            val end = if (index + 1 < lineStarts.size) lineStarts[index + 1] - 1 else text.length
            val gutter = "${index + 1}".padStart(gutterWidth) + "  "
            // The gutter is not selectable: all original characters map after it.
            for (originalOffset in start..end) offsets[originalOffset] = length + gutter.length + originalOffset - start
            if (index == activeLine) {
                pushStyle(SpanStyle(background = activeLineColor))
                append(gutter)
                append(text.substring(start, end.coerceAtLeast(start)))
                pop()
            } else {
                pushStyle(SpanStyle(color = Color.Gray))
                append(gutter)
                pop()
                append(text.substring(start, end.coerceAtLeast(start)))
            }
            if (end < text.length) {
                offsets[end] = length
                append('\n')
            }
        }
        if (text.isEmpty()) offsets[0] = 0
        matches.forEachIndexed { index, range ->
            val transformedStart = offsets[range.first]
            val transformedEnd = offsets[(range.last + 1).coerceAtMost(text.length)]
            if (transformedEnd > transformedStart) {
                addStyle(
                    SpanStyle(
                        background = if (index == activeMatch) activeSearchColor else searchColor,
                        color = if (index == activeMatch) activeSearchContentColor else searchContentColor,
                    ),
                    transformedStart,
                    transformedEnd,
                )
            }
        }
    }
    val mapping = object : OffsetMapping {
        override fun originalToTransformed(offset: Int): Int = offsets[offset.coerceIn(0, text.length)]
        override fun transformedToOriginal(offset: Int): Int {
            // Binary-search the monotonically increasing original-to-transformed map.
            var low = 0
            var high = text.length
            while (low < high) {
                val middle = (low + high + 1) / 2
                if (offsets[middle] <= offset) low = middle else high = middle - 1
            }
            return low
        }
    }
    TransformedText(output, mapping)
}
