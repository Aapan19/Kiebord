package com.codepotro.borno.feature.ime.action

/**
 * Pure helper utilities for deciding whether Auto-Space after Suggestion should
 * insert a trailing space based on user preference, layout flags, candidate text,
 * and cursor position in the text field.
 */
object AutoSpaceUtils {

    private fun isIgnorableAfterCursor(c: Char): Boolean =
        c == '\u200B' || c == '\u200C' || c == '\u200D' ||
            c == '\uFEFF' || c == '\u2060' || c == '\uFFFC'

    private fun isHorizontalWhitespace(c: Char): Boolean =
        c == ' ' || c == '\t' || c == '\u00A0'

    private fun isAttachingPunctuation(c: Char): Boolean = when (c) {
        '.', ',', '!', '?', ':', ';', '।', '॥', ')', ']', '}', '%', '…', '—', '\'', '"', '’', '”' -> true
        else -> false
    }

    fun shouldAutoSpaceAfterSuggestion(
        isPreferenceEnabled: Boolean,
        layoutNoAutoSpace: Boolean,
        candidateText: String,
        textAfterCursor: CharSequence?
    ): Boolean {
        if (!isPreferenceEnabled) return false
        if (layoutNoAutoSpace) return false
        if (candidateText.isEmpty() || candidateText.last().isWhitespace()) return false
        if (textAfterCursor.isNullOrEmpty()) return true
        var i = 0
        while (i < textAfterCursor.length && isIgnorableAfterCursor(textAfterCursor[i])) {
            i++
        }
        if (i >= textAfterCursor.length) return true
        val next = textAfterCursor[i]
        return !isHorizontalWhitespace(next) && !isAttachingPunctuation(next)
    }
}
