package com.example

import com.example.core.engine.HistoryManager
import com.example.core.engine.LayerType
import com.example.core.engine.PixoraDocument
import com.example.core.engine.PixoraLayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun historyManager_undoRedoJumpRevert() {
        val h = HistoryManager(maxEntries = 10)
        val d0 = PixoraDocument(id = "p1", name = "Start")
        val d1 = d0.copy(layers = listOf(PixoraLayer(name = "Text", type = LayerType.TEXT, text = "Hi")))
        val d2 = d1.copy(name = "Final")

        h.reset(d0, "Init")
        assertFalse(h.canUndo)
        h.push(d1, "Add Text")
        h.push(d2, "Rename")

        assertTrue(h.canUndo)
        assertEquals(d1, h.undo())
        assertTrue(h.canRedo)
        assertEquals(d2, h.redo())
        assertEquals(d0, h.revertToOriginal())
        assertEquals(0, h.currentIndex)
    }
}
