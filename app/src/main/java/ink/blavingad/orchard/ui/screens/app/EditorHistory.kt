package ink.blavingad.orchard.ui.screens.app

/**
 * Small, deterministic undo/redo history for the text editor.
 * The current value is always the value returned by the last update/undo/redo.
 */
class EditorHistory(initial: String, private val limit: Int = 100) {
    private val past = ArrayDeque<String>()
    private val future = ArrayDeque<String>()
    private var current: String = initial

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    fun update(value: String) {
        if (value == current) return
        past.addLast(current)
        while (past.size > limit) past.removeFirst()
        future.clear()
        current = value
    }

    fun undo(): String? {
        if (past.isEmpty()) return null
        future.addLast(current)
        current = past.removeLast()
        return current
    }

    fun redo(): String? {
        if (future.isEmpty()) return null
        past.addLast(current)
        current = future.removeLast()
        return current
    }
}

fun findEditorMatches(text: String, query: String): List<IntRange> {
    if (query.isEmpty()) return emptyList()
    val result = mutableListOf<IntRange>()
    var from = 0
    while (from <= text.length - query.length) {
        val index = text.indexOf(query, from, ignoreCase = true)
        if (index < 0) break
        result.add(index until index + query.length)
        from = index + query.length
    }
    return result
}

fun editorLineStarts(text: String): List<Int> = buildList {
    add(0)
    text.forEachIndexed { index, char -> if (char == '\n') add(index + 1) }
}
