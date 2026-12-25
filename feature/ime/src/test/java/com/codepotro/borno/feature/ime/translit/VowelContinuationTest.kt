package com.codepotro.borno.feature.ime.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VowelContinuationTest {
    @Test
    fun appliesOnlyToVowelsAfterAConsonant() {
        assertTrue(VowelContinuation.applies("মৌর", "I"))
        assertFalse(VowelContinuation.applies("মৌর", "k"))
        assertFalse(VowelContinuation.applies("মৌ", "I"))
        assertFalse(VowelContinuation.applies("মৌর ", "I"))
        assertFalse(VowelContinuation.applies("", "I"))
    }

    @Test
    fun findsTheWholeWordBeforeTheCursor() {
        assertEquals("মৌরী", VowelContinuation.wordBeforeCursor("এক মৌরী"))
        assertEquals("মৌরী", VowelContinuation.wordBeforeCursor("শেষ।মৌরী"))
        assertEquals("", VowelContinuation.wordBeforeCursor("মৌরী "))
    }

    @Test
    fun takesOnlyWhatFollowsTheCarrier() {
        val engine = mapOf("kI" to "কী", "ko" to "ক")
        assertEquals("ী", VowelContinuation.resolve("I") { engine.getValue(it) })
        assertNull(VowelContinuation.resolve("o") { engine.getValue(it) })
    }
}
