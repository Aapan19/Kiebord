package com.codepotro.borno.feature.ime.action

import android.text.TextUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CapsModeUtilsTest {

    private val allModes = TextUtils.CAP_MODE_CHARACTERS or TextUtils.CAP_MODE_WORDS or TextUtils.CAP_MODE_SENTENCES
    private val sentencesOnly = TextUtils.CAP_MODE_SENTENCES

    @Test
    fun testEmptyBufferYieldsSentenceCaps() {
        val mode = CapsModeUtils.getCapsMode("", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, mode)
    }

    @Test
    fun testLeadingWhitespaceAndNewlinesYieldSentenceCaps() {
        val spaceOnly = CapsModeUtils.getCapsMode("   ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, spaceOnly)

        val newlineOnly = CapsModeUtils.getCapsMode("\n", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, newlineOnly)

        val paragraphStart = CapsModeUtils.getCapsMode("First paragraph.\n\n", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, paragraphStart)
    }

    @Test
    fun testMidWordDoesNotCapitalize() {
        // e.g. cursor at nor|mal
        val mode = CapsModeUtils.getCapsMode("this is a nor", sentencesOnly)
        assertEquals(0, mode)

        val modeAll = CapsModeUtils.getCapsMode("nor", allModes)
        // Mid-word without whitespace before cursor should only have CHARACTERS if requested
        assertEquals(TextUtils.CAP_MODE_CHARACTERS, modeAll)
    }

    @Test
    fun testWordFollowedBySpaceYieldsWordCapsNotSentenceCaps() {
        val mode = CapsModeUtils.getCapsMode("this is a ", allModes)
        assertTrue((mode and TextUtils.CAP_MODE_WORDS) != 0)
        assertEquals(0, mode and TextUtils.CAP_MODE_SENTENCES)
    }

    @Test
    fun testSentenceTerminatorsWithSpaceYieldSentenceCaps() {
        val period = CapsModeUtils.getCapsMode("Hello. ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, period)

        val question = CapsModeUtils.getCapsMode("How are you? ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, question)

        val exclamation = CapsModeUtils.getCapsMode("Great job! ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, exclamation)

        val banglaDari = CapsModeUtils.getCapsMode("আমি ভালো আছি। ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, banglaDari)

        val banglaDoubleDari = CapsModeUtils.getCapsMode("গল্পের শেষ॥ ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, banglaDoubleDari)
    }

    @Test
    fun testPeriodWithoutSpaceDoesNotYieldSentenceCaps() {
        val dot = CapsModeUtils.getCapsMode("Hello.", sentencesOnly)
        assertEquals(0, dot)

        val decimal = CapsModeUtils.getCapsMode("3.14", sentencesOnly)
        assertEquals(0, decimal)

        val script = CapsModeUtils.getCapsMode("./script", sentencesOnly)
        assertEquals(0, script)
    }

    @Test
    fun testAbbreviationDoesNotYieldSentenceCaps() {
        val eg = CapsModeUtils.getCapsMode("e.g. ", sentencesOnly)
        assertEquals(0, eg)
    }

    @Test
    fun testPunctuationWithQuotesAndBrackets() {
        val quotePeriod = CapsModeUtils.getCapsMode("\"Hello.\" ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, quotePeriod)

        val bracketExclamation = CapsModeUtils.getCapsMode("(Awesome!) ", sentencesOnly)
        assertEquals(TextUtils.CAP_MODE_SENTENCES, bracketExclamation)
    }

    // ---------- Cursor position awareness (keyboard reopen scenario) ----------

    @Test
    fun testCursorAtStartOfTextYieldsSentenceCaps() {
        // Keyboard reopened with cursor at the very beginning
        val mode = CapsModeUtils.getCapsMode("", allModes)
        assertTrue((mode and TextUtils.CAP_MODE_SENTENCES) != 0)
        assertTrue((mode and TextUtils.CAP_MODE_WORDS) != 0)
    }

    @Test
    fun testCursorMidSentenceDoesNotYieldSentenceCaps() {
        // Keyboard reopened with cursor mid-sentence (after "Hello world ")
        // Text before cursor ends with a space but no sentence terminator
        val mode = CapsModeUtils.getCapsMode("Hello world ", allModes)
        assertEquals(0, mode and TextUtils.CAP_MODE_SENTENCES)
        assertTrue((mode and TextUtils.CAP_MODE_WORDS) != 0)
    }

    @Test
    fun testCursorMidWordDoesNotCapitalize() {
        // Keyboard reopened with cursor mid-word (after "Hel")
        val mode = CapsModeUtils.getCapsMode("Hel", allModes)
        assertEquals(0, mode and TextUtils.CAP_MODE_SENTENCES)
        assertEquals(0, mode and TextUtils.CAP_MODE_WORDS)
        // Only CHARACTERS mode may be active
        assertEquals(TextUtils.CAP_MODE_CHARACTERS, mode and TextUtils.CAP_MODE_CHARACTERS)
    }

    @Test
    fun testCursorAfterSentenceTerminatorYieldsSentenceCaps() {
        // Keyboard reopened with cursor after a sentence terminator + space
        val mode = CapsModeUtils.getCapsMode("Hello world. ", allModes)
        assertTrue((mode and TextUtils.CAP_MODE_SENTENCES) != 0)
    }

    @Test
    fun testCursorAfterNewlineYieldsSentenceCaps() {
        // Keyboard reopened with cursor at start of a new line
        val mode = CapsModeUtils.getCapsMode("Hello world.\n", allModes)
        assertTrue((mode and TextUtils.CAP_MODE_SENTENCES) != 0)
    }

    @Test
    fun testCursorPositionMattersNotEndOfText() {
        // Simulate: full text is "Hello. World" but cursor is after "Hello. "
        // Only the text before the cursor is passed to getCapsMode
        val textBeforeCursor = "Hello. "
        val mode = CapsModeUtils.getCapsMode(textBeforeCursor, allModes)
        assertTrue((mode and TextUtils.CAP_MODE_SENTENCES) != 0)

        // Same full text but cursor after "Hello. World" (mid-second-sentence, no terminator)
        val textBeforeCursor2 = "Hello. World"
        val mode2 = CapsModeUtils.getCapsMode(textBeforeCursor2, allModes)
        assertEquals(0, mode2 and TextUtils.CAP_MODE_SENTENCES)
    }
}

