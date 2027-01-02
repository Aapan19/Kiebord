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
    fun aSpokenMarkCanReplaceAGuessedOne() {
        val tracker = VoiceSessionTracker()
        val text = "যাই। "
        assertEquals("যাই? ", apply(text, tracker.onPunctuation("?", true) { n -> text.takeLast(n) }))
    }

    @Test
    fun offlineEventLinesBecomePieces() {
        assertEquals(
            listOf(OfflineTranscript.Piece("আমি যাই।", true), OfflineTranscript.Piece("তুমি", false)),
            OfflineTranscript.parse("C\tআমি যাই.\nP\tতুমি\nP\t\n")
        )
    }

    @Test
    fun aSentenceGetsOneEndMark() {
        assertEquals("আমি যাই।", OfflineTranscript.clean("আমি যাই।."))
        assertEquals("আমি যাই।", OfflineTranscript.clean("আমি যাই.।"))
        assertEquals("কেমন আছ? ভালো।", OfflineTranscript.clean("কেমন আছ?. ভালো."))
        assertEquals("I paid 2.5 taka.", OfflineTranscript.clean("I paid 2.5 taka."))
        assertEquals(emptyList<OfflineTranscript.Piece>(), OfflineTranscript.parse("C\t.\n"))
    }

    @Test
    fun chineseIsNotSpaced() {
        val tracker = VoiceSessionTracker()
        assertEquals("你好。", apply("", tracker.onFinalResult("你好。") { "" }))
    }

    @Test
    fun aMarkWithoutAShownWordStillJoins() {
        val tracker = VoiceSessionTracker()
        assertEquals("ভাই, ", apply("ভাই ", tracker.onPunctuation(",") { n -> "ভাই ".takeLast(n) }))
        assertEquals("ক\n, ", apply("ক\n", tracker.onPunctuation(",") { n -> "ক\n".takeLast(n) }))
    }
}
