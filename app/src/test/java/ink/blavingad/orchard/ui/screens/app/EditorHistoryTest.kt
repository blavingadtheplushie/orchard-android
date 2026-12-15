package ink.blavingad.orchard.ui.screens.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorHistoryTest {
    @Test fun `undo and redo restore complete values`() {
        val history = EditorHistory("one")
        assertFalse(history.canUndo)
        assertNull(history.undo())
        history.update("two")
        history.update("three")
        assertTrue(history.canUndo)
        assertEquals("two", history.undo())
        assertEquals("one", history.undo())
        assertNull(history.undo())
        assertEquals("two", history.redo())
        assertEquals("three", history.redo())
        assertNull(history.redo())
    }

    @Test fun `new edit clears redo and duplicate edits do not grow history`() {
        val history = EditorHistory("one")
        history.update("two")
        history.update("two")
        assertEquals("one", history.undo())
        assertEquals("two", history.redo())
        history.update("three")
        assertFalse(history.canRedo)
        assertEquals("two", history.undo())
    }

    @Test fun `history is bounded`() {
        val history = EditorHistory("0", limit = 3)
        repeat(10) { history.update("${it + 1}") }
        assertEquals("9", history.undo())
        assertEquals("8", history.undo())
        assertEquals("7", history.undo())
        assertNull(history.undo())
    }

    @Test fun `search is case insensitive and does not loop on empty query`() {
        assertEquals(listOf(0..2, 8..10), findEditorMatches("One two ONE", "one"))
        assertEquals(emptyList<IntRange>(), findEditorMatches("anything", ""))
        assertEquals(emptyList<IntRange>(), findEditorMatches("short", "not present"))
    }

    @Test fun `line starts include empty lines and trailing line`() {
        assertEquals(listOf(0), editorLineStarts(""))
        assertEquals(listOf(0, 4, 5, 9), editorLineStarts("one\n\nTwo\n"))
    }
}
