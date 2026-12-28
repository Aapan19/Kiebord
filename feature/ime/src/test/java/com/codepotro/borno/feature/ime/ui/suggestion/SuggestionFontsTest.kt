package com.codepotro.borno.feature.ime.ui.suggestion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionFontsTest {
    @Test
    fun onlyFontNamesAreKept() {
        assertEquals("Lipi Palash.ttf", SuggestionFonts.safeName("Lipi Palash.TTF"))
        assertEquals("a_b.otf", SuggestionFonts.safeName("../x/a.b.otf"))
        assertNull(SuggestionFonts.safeName("photo.png"))
        assertNull(SuggestionFonts.safeName(".ttf"))
        assertNull(SuggestionFonts.safeName(null))
    }

    @Test
    fun fontsAreRecognisedByTheirFirstBytes() {
        assertTrue(SuggestionFonts.looksLikeFont(byteArrayOf(0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)))
        assertTrue(SuggestionFonts.looksLikeFont("OTTO00000000".toByteArray()))
        assertFalse(SuggestionFonts.looksLikeFont("not a font at all".toByteArray()))
        assertFalse(SuggestionFonts.looksLikeFont(byteArrayOf(0, 1)))
    }
}
