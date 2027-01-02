package com.codepotro.borno.feature.ime.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VoicePunctuationTest {
    private fun apply(text: String, edit: VoiceTextEdit) = text.dropLast(edit.deleteBeforeCursor) + edit.textToInsert

    @Test
    fun aNameSaidAloneIsAMark() {
        assertEquals("।", VoicePunctuation.markFor("দাড়ি"))
        assertEquals("।", VoicePunctuation.markFor("দা\u09DCি"))
        assertEquals(",", VoicePunctuation.markFor(" কমা "))
        assertEquals(":", VoicePunctuation.markFor("কোলন।"))
        assertEquals(";", VoicePunctuation.markFor("সেমিকোলন"))
        assertEquals("?", VoicePunctuation.markFor("Question mark"))
        assertEquals("!", VoicePunctuation.markFor("বিস্ময় বোধক"))
        assertEquals("!", VoicePunctuation.markFor("বিস্ময়-বোধক চিহ্ন।"))
        assertEquals("?", VoicePunctuation.markFor("প্রশ্ন বোধক"))
    }

    @Test
    fun englishNamesAndJoiningMarks() {
        assertEquals(".", VoicePunctuation.markFor("Full stop."))
        assertEquals("!", VoicePunctuation.markFor("exclamation mark"))
        assertEquals("?", VoicePunctuation.markFor("কোয়েশ্চন মার্ক"))
        assertEquals("!", VoicePunctuation.markFor("এক্সক্লেমেশন মার্ক"))
        assertEquals("-", VoicePunctuation.markFor("হাইফেন"))
        assertEquals("—", VoicePunctuation.markFor("Dash"))
        assertEquals("/", VoicePunctuation.markFor("স্ল্যাশ"))
        val tracker = VoiceSessionTracker()
        var text = "আমি "
        text = apply(text, tracker.onPunctuation("-") { n -> text.takeLast(n) })
        text = apply(text, tracker.onFinalResult("তুমি") { n -> text.takeLast(n) })
        assertEquals("আমি-তুমি ", text)
    }

    @Test
    fun ordinarySpeechIsLeftAlone() {
        assertNull(VoicePunctuation.markFor("দাম কমা"))
        assertNull(VoicePunctuation.markFor("তার দাড়ি"))
        assertNull(VoicePunctuation.markFor(""))
    }

    @Test
    fun theMarkReplacesTheShownWordAndJoinsThePreviousOne() {
        val tracker = VoiceSessionTracker()
        var text = "আমি যাই "
        text = apply(text, tracker.onPartialResult("দাড়ি") { n -> text.takeLast(n) })
        text = apply(text, tracker.onPunctuation("।") { n -> text.takeLast(n) })
        assertEquals("আমি যাই। ", text)
    }

    @Test
    fun aMarkWithoutAShownWordStillJoins() {
        val tracker = VoiceSessionTracker()
        assertEquals("ভাই, ", apply("ভাই ", tracker.onPunctuation(",") { n -> "ভাই ".takeLast(n) }))
        assertEquals("ক\n, ", apply("ক\n", tracker.onPunctuation(",") { n -> "ক\n".takeLast(n) }))
    }
}
