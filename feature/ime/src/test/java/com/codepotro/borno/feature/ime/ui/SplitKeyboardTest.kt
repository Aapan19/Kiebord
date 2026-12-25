package com.codepotro.borno.feature.ime.ui

import com.codepotro.borno.common.model.KeyDef
import com.codepotro.borno.common.model.KeyRow
import com.codepotro.borno.common.model.KeyType
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitKeyboardTest {
    private fun letters(count: Int) = List(count) { KeyDef(label = "a") }

    @Test
    fun evenRowSplitsInHalf() {
        assertEquals(5, SplitKeyboard.gapIndex(KeyRow(letters(10))))
    }

    @Test
    fun middleKeyStaysOnTheLeft() {
        assertEquals(5, SplitKeyboard.gapIndex(KeyRow(letters(9))))
    }

    @Test
    fun spaceAcrossTheMiddleBecomesTwo() {
        val row = KeyRow(letters(2) + KeyDef(label = " ", type = KeyType.SPACE, widthWeight = 6f) + letters(2))
        val split = SplitKeyboard.splitSpace(row)
        assertEquals(6, split.keys.size)
        assertEquals(3f, split.keys[2].widthWeight, 0.001f)
        assertEquals(3f, split.keys[3].widthWeight, 0.001f)
        assertEquals(3, SplitKeyboard.gapIndex(split))
    }
}
