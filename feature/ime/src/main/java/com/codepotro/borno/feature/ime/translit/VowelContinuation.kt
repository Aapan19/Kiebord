package com.codepotro.borno.feature.ime.translit

/**
 * A vowel typed right after a Bengali consonant that is already in the text (for example after
 * deleting the last letters of a word) continues that word: মৌর + I gives মৌরী, not মৌরঈ.
 */
internal object VowelContinuation {
    private const val CARRIER_RAW = "k"
    private const val CARRIER = "ক"
    private const val VOWEL_KEYS = "aAiIuUeEoO"

    fun applies(textBefore: CharSequence?, key: String): Boolean {
        val previous = textBefore?.lastOrNull() ?: return false
        return key.length == 1 && key[0] in VOWEL_KEYS && isConsonant(previous)
    }

    /**
     * The whole Bengali word that ends at the cursor: the part already in the text plus the letters
     * being composed. Punctuation such as । ends a word.
     */
    fun wordBeforeCursor(textBefore: CharSequence?): String =
        textBefore?.toString().orEmpty().takeLastWhile {
            it in '\u0980'..'\u09FF' || it == '\u200C' || it == '\u200D'
        }

    private fun isConsonant(c: Char): Boolean =
        c in '\u0995'..'\u09B9' || c == '\u09BC' || c == '\u09DC' || c == '\u09DD' || c == '\u09DF'

    /**
     * What [raw] adds after a consonant, using the engine's own rules. Null when it adds nothing
     * visible (the inherent o) or cannot be separated, so the normal spelling is used.
     */
    fun resolve(raw: String, transliterate: (String) -> String): String? {
        val joined = transliterate(CARRIER_RAW + raw)
        return if (joined.length > 1 && joined.startsWith(CARRIER)) joined.substring(CARRIER.length) else null
    }
}
