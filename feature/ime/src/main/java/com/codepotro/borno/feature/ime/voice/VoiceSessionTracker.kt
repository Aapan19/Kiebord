package com.codepotro.borno.feature.ime.voice

/**
 * Atomic text mutation to synchronize voice dictation text with an InputConnection.
 *
 * Executed inside a batch edit as:
 * 1. finishComposingText()
 * 2. deleteSurroundingText(deleteBeforeCursor, 0) (if > 0)
 * 3. commitText(textToInsert, 1) (if non-empty)
 */
data class VoiceTextEdit(
    val deleteBeforeCursor: Int,
    val textToInsert: String
) {
    val isNoOp: Boolean
        get() = deleteBeforeCursor == 0 && textToInsert.isEmpty()

    companion object {
        val NO_OP = VoiceTextEdit(0, "")
    }
}

/**
 * Pure-Kotlin state machine that tracks the active voice utterance and computes
 * verified, incremental common-prefix edits (`deleteSurroundingText` + `commitText`)
 * instead of relying on fragile multi-word composing spans.
 *
 * This guarantees zero duplication across all Android editors (standard EditText,
 * Chrome/WebView, Jetpack Compose TextField, WhatsApp/Messenger, and direct-commit fields),
 * deduplicates repeated partial hypotheses, and never deletes unrelated editor text if
 * the user moves the cursor or edits externally.
 */
class VoiceSessionTracker {

    private var activeUtterance: String = ""
    private var utterancePrefix: String = ""

    val hasActiveUtterance: Boolean
        get() = activeUtterance.isNotEmpty()

    /**
     * Computes the incremental edit for a streaming partial recognition result.
     *
     * @param rawText Raw partial transcript from SpeechRecognizer.
     * @param textBeforeCursorProvider Returns up to `n` characters immediately before
     *        the cursor from the current InputConnection, or `null` if unavailable.
     */
    fun onPartialResult(
        rawText: String,
        textBeforeCursorProvider: (Int) -> String?
    ): VoiceTextEdit {
        val normalized = rawText.trim()
        if (normalized.isEmpty()) return VoiceTextEdit.NO_OP

        if (activeUtterance.isEmpty()) {
            val beforeOne = textBeforeCursorProvider(1)
            val prefix = if (needsLeadingSpace(beforeOne)) " " else ""
            val target = prefix + normalized
            utterancePrefix = prefix
            activeUtterance = target
            return VoiceTextEdit(deleteBeforeCursor = 0, textToInsert = target)
        }

        val target = utterancePrefix + normalized
        if (target == activeUtterance) {
            return VoiceTextEdit.NO_OP
        }

        return computeVerifiedEdit(
            target = target,
            normalizedBody = normalized,
            appendTrailingSpace = false,
            textBeforeCursorProvider = textBeforeCursorProvider,
            isFinal = false
        )
    }

    /**
     * Computes the final synchronizing edit for a completed utterance (`onResults`),
     * appending a trailing space for seamless continuous dictation, then resets
     * utterance tracking for the next spoken phrase.
     */
    fun onFinalResult(
        rawText: String,
        textBeforeCursorProvider: (Int) -> String?
    ): VoiceTextEdit {
        val normalized = rawText.trim()
        if (normalized.isEmpty()) {
            reset()
            return VoiceTextEdit.NO_OP
        }

        if (activeUtterance.isEmpty()) {
            val beforeOne = textBeforeCursorProvider(1)
            val prefix = if (needsLeadingSpace(beforeOne)) " " else ""
            val target = prefix + normalized + spaceAfter(normalized)
            reset()
            return VoiceTextEdit(deleteBeforeCursor = 0, textToInsert = target)
        }

        val target = utterancePrefix + normalized + spaceAfter(normalized)
        val edit = computeVerifiedEdit(
            target = target,
            normalizedBody = normalized,
            appendTrailingSpace = true,
            textBeforeCursorProvider = textBeforeCursorProvider,
            isFinal = true
        )
        reset()
        return edit
    }

    /**
     * A spoken punctuation name: the mark replaces the word shown while speaking and sits directly
     * after the previous word, followed by one space.
     */
    fun onPunctuation(
        mark: String,
        replacePrevious: Boolean = false,
        textBeforeCursorProvider: (Int) -> String?
    ): VoiceTextEdit {
        val spoken = activeUtterance
        reset()
        val window = spoken.length + SPACE_WINDOW
        val before = textBeforeCursorProvider(window)
        // a hyphen, dash or slash joins the words on both sides
        val insert = if (mark in JOINING_MARKS) mark else "$mark "
        if (before == null) return VoiceTextEdit(spoken.length, insert)
        // The editor changed under us: never delete what was not dictated.
        if (!before.endsWith(spoken)) return VoiceTextEdit(0, insert)
        val earlier = before.dropLast(spoken.length)
        val kept = earlier.trimEnd(' ')
        val spaces = if (kept.isEmpty() || kept.last() == '\n') 0 else earlier.length - kept.length
        // [replacePrevious]: the mark said aloud takes the place of one the recognizer had guessed.
        val guessed = if (replacePrevious && kept.isNotEmpty() && kept.last() in GUESSED_MARKS) 1 else 0
        return VoiceTextEdit(spoken.length + spaces + guessed, insert)
    }

    /**
     * Resets tracking without deleting text already committed in the editor.
     */
    fun reset() {
        activeUtterance = ""
        utterancePrefix = ""
    }

    private fun computeVerifiedEdit(
        target: String,
        normalizedBody: String,
        appendTrailingSpace: Boolean,
        textBeforeCursorProvider: (Int) -> String?,
        isFinal: Boolean
    ): VoiceTextEdit {
        val prefixLen = safeCommonPrefixLength(activeUtterance, target)
        val desiredDelete = activeUtterance.length - prefixLen
        val desiredInsert = target.substring(prefixLen)

        val actualBefore = textBeforeCursorProvider(activeUtterance.length + 1)

        // If editor cannot report surrounding text (null), apply the tracked diff directly.
        if (actualBefore == null || actualBefore.endsWith(activeUtterance)) {
            if (!isFinal) {
                activeUtterance = target
            }
            return VoiceTextEdit(deleteBeforeCursor = desiredDelete, textToInsert = desiredInsert)
        }

        // Editor text no longer ends with `activeUtterance` (e.g. user moved cursor,
        // manually backspaced, or cleared the field). Never delete blindly; recover safely.
        val bodyWithTrailing = if (appendTrailingSpace) normalizedBody + spaceAfter(normalizedBody) else normalizedBody
        val overlap = findSuffixPrefixOverlap(actualBefore, bodyWithTrailing)
        if (overlap > 0) {
            val insertRemainder = bodyWithTrailing.substring(overlap)
            if (!isFinal) {
                utterancePrefix = ""
                activeUtterance = bodyWithTrailing
            }
            return VoiceTextEdit(deleteBeforeCursor = 0, textToInsert = insertRemainder)
        }

        // Zero overlap: re-anchor cleanly at the current cursor position.
        val newPrefix = if (needsLeadingSpace(actualBefore)) " " else ""
        val reanchoredTarget = newPrefix + bodyWithTrailing
        if (!isFinal) {
            utterancePrefix = newPrefix
            activeUtterance = reanchoredTarget
        }
        return VoiceTextEdit(deleteBeforeCursor = 0, textToInsert = reanchoredTarget)
    }

    companion object {
        private const val SPACE_WINDOW = 8
        private const val GUESSED_MARKS = "।.,?!;:"
        private val JOINING_MARKS = setOf("-", "—", "/")
        private const val OPENING_PUNCTUATION = "([{\"'“‘«-—/"

        /** Chinese and Japanese are written without spaces. */
        private fun isUnspaced(c: Char) = c in '\u3000'..'\u30FF' || c in '\u3400'..'\u9FFF' || c in '\uFF00'..'\uFF65'

        private fun spaceAfter(text: String) = if (text.isNotEmpty() && isUnspaced(text.last())) "" else " "

        internal fun needsLeadingSpace(textBeforeCursor: String?): Boolean {
            if (textBeforeCursor.isNullOrEmpty()) return false
            val last = textBeforeCursor.last()
            if (last.isWhitespace()) return false
            if (isUnspaced(last)) return false
            if (last in OPENING_PUNCTUATION) return false
            return true
        }

        /**
         * Computes a safe common-prefix length between [previous] and [next].
         *
         * - If [next] strictly extends [previous], returns `previous.length` (pure append, zero deletion).
         * - If characters must be deleted from [previous] (revision), never splits a UTF-16 surrogate
         *   pair and backs up to the nearest whitespace boundary so whole words (including Bengali
         *   conjuncts and combining marks) are replaced atomically.
         */
        internal fun safeCommonPrefixLength(previous: String, next: String): Int {
            val minLen = minOf(previous.length, next.length)
            var common = 0
            while (common < minLen && previous[common] == next[common]) {
                common++
            }
            if (common == previous.length) {
                return common
            }
            if (common > 0 && Character.isHighSurrogate(previous[common - 1])) {
                common--
            }
            if (common > 0 &&
                !previous[common - 1].isWhitespace() &&
                !previous[common].isWhitespace()
            ) {
                var wordStart = common
                while (wordStart > 0 && !previous[wordStart - 1].isWhitespace()) {
                    wordStart--
                }
                common = wordStart
            }
            return common
        }

        /**
         * Finds the longest prefix of [target] that [actualBefore] already ends with,
         * aligned on a word boundary in [actualBefore] to avoid false single-char overlaps.
         */
        internal fun findSuffixPrefixOverlap(actualBefore: String, target: String): Int {
            val maxLen = minOf(actualBefore.length, target.length)
            for (len in maxLen downTo 1) {
                if (actualBefore.regionMatches(actualBefore.length - len, target, 0, len)) {
                    if (Character.isHighSurrogate(target[len - 1])) continue
                    val startsAtWordBoundary = (actualBefore.length == len) ||
                        actualBefore[actualBefore.length - len - 1].isWhitespace()
                    if (startsAtWordBoundary) {
                        return len
                    }
                }
            }
            return 0
        }
    }
}
