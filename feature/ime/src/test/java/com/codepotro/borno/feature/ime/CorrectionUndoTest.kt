package com.codepotro.borno.feature.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CorrectionUndoTest {
    @Test
    fun changedWordCanBeUndone() {
        val undo = CorrectionUndo.of(typed = "carta", committed = "চারটা", plain = "চার্তা")!!
        assertEquals("চার্তা", undo.replacement)
        assertTrue(undo.matches("চারটা "))
        assertEquals("চারটা ".length, undo.lengthWithSpace)
    }

    @Test
    fun unchangedOrEnglishWordsAreLeftAlone() {
        assertNull(CorrectionUndo.of(typed = "ami", committed = "আমি", plain = "আমি"))
        assertNull(CorrectionUndo.of(typed = "hello", committed = "hello", plain = "হেল্লো"))
    }

    @Test
    fun doesNotMatchAfterTheTextMovedOn() {
        val undo = CorrectionUndo("চারটা", "চার্টা")
        assertFalse(undo.matches("চারটা"))
        assertFalse(undo.matches("রটা  "))
        assertFalse(undo.matches(null))
    }
}
