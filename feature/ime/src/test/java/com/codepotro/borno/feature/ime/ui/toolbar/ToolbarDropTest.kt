package com.codepotro.borno.feature.ime.ui.toolbar

import org.junit.Assert.assertEquals
import org.junit.Test

class ToolbarDropTest {
    private val centers = listOf(50f, 150f, 250f)

    @Test
    fun insertsWhereTheFingerIs() {
        assertEquals(0, ToolbarDrop.insertIndex(centers, 10f))
        assertEquals(1, ToolbarDrop.insertIndex(centers, 140f))
        assertEquals(2, ToolbarDrop.insertIndex(centers, 160f))
        assertEquals(3, ToolbarDrop.insertIndex(centers, 400f))
        assertEquals(0, ToolbarDrop.insertIndex(emptyList(), 100f))
    }

    @Test
    fun picksTheNearestIconWhenFull() {
        assertEquals(0, ToolbarDrop.nearestIndex(centers, 0f))
        assertEquals(1, ToolbarDrop.nearestIndex(centers, 190f))
        assertEquals(2, ToolbarDrop.nearestIndex(centers, 900f))
        assertEquals(-1, ToolbarDrop.nearestIndex(emptyList(), 100f))
    }
}
