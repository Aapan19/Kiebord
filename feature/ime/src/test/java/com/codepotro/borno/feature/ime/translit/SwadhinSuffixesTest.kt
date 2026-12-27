package com.codepotro.borno.feature.ime.translit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SwadhinSuffixesTest {
    private val list = mapOf(
        "amar" to listOf("আমার", "আম্মার"),
        "normal" to listOf("নরমাল"),
        "boi" to listOf("বই"),
        "bari" to listOf("বাড়ি"),
        "tom" to listOf("Tom")
    )

    private fun words(raw: String) = SwadhinSuffixes.compose(raw) { list[it].orEmpty() }.map { it.word }

    @Test
    fun reportedWordsAreOffered() {
        assertEquals("আমারটা", words("amarta").first())
        assertTrue("নরমালি" in words("normali"))
        assertTrue("নরমালই" in words("normali"))
    }

    @Test
    fun onlyClearEndingsOnLongStemsMayLead() {
        assertTrue(SwadhinSuffixes.compose("amarta") { list[it].orEmpty() }.first().clear)
        assertFalse(SwadhinSuffixes.compose("normali") { list[it].orEmpty() }.any { it.clear })
        assertFalse(SwadhinSuffixes.compose("boiguli") { list[it].orEmpty() }.first().clear)
    }

    @Test
    fun vowelSignsOnlyFollowConsonants() {
        assertEquals(listOf("বইগুলি"), words("boiguli"))
        assertFalse(words("barii").any { it == "বাড়িি" })
    }

    @Test
    fun nothingIsBuiltWithoutAListedBanglaStem() {
        assertTrue(words("xyzta").isEmpty())
        assertTrue(words("tomta").isEmpty())
        assertTrue(words("ta").isEmpty())
    }
}
