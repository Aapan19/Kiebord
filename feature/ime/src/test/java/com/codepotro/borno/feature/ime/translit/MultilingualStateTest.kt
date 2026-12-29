package com.codepotro.borno.feature.ime.translit

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MultilingualStateTest {
    @Test
    fun startsInBangla() {
        assertFalse(MultilingualState().isEnglish)
    }

    @Test
    fun pickingASuggestionSwitchesLanguage() {
        val state = MultilingualState()
        state.onSuggestionPicked("hello", isEnglishCandidate = true)
        assertTrue(state.isEnglish)
        state.onSuggestionPicked("কেমন", isEnglishCandidate = false)
        assertFalse(state.isEnglish)
    }

    @Test
    fun emojiOrSymbolsKeepTheCurrentLanguage() {
        val state = MultilingualState()
        state.onSuggestionPicked("hello", isEnglishCandidate = true)
        state.onSuggestionPicked("🙂", isEnglishCandidate = false)
        assertTrue(state.isEnglish)
    }
}
