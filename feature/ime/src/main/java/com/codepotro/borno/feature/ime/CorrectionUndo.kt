package com.codepotro.borno.feature.ime

/**
 * A word the keyboard changed when space was pressed. The first backspace right after that space
 * puts [replacement] in place of [committed].
 */
internal data class CorrectionUndo(val committed: String, val replacement: String) {
    /** True while the cursor is still right after the committed word and its space. */
    fun matches(textBeforeCursor: CharSequence?): Boolean =
        textBeforeCursor?.toString() == "$committed "

    val lengthWithSpace: Int get() = committed.length + 1

    companion object {
        /** Null when there is nothing to undo: the word is what was typed, or its plain spelling. */
        fun of(typed: String, committed: String, plain: String): CorrectionUndo? =
            if (plain.isBlank() || committed == plain || committed == typed) null
            else CorrectionUndo(committed, plain)
    }
}
