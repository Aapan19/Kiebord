package com.codepotro.borno.feature.ime.voice

/**
 * Turns a spoken punctuation name into its mark. Only a phrase that is nothing but the name counts,
 * so that "দাম কমা" stays as words. Saying the name alone, after a pause, writes the mark.
 */
object VoicePunctuation {
    private val BANGLA = mapOf(
        "দাড়ি" to "।", "দাঁড়ি" to "।", "দারি" to "।",
        "কমা" to ",",
        "কোলন" to ":",
        "সেমিকোলন" to ";", "সেমি কোলন" to ";", "সেমি-কোলন" to ";",
        "প্রশ্নবোধক" to "?", "প্রশ্নবোধক চিহ্ন" to "?",
        "বিস্ময়বোধক" to "!", "বিস্ময়বোধক চিহ্ন" to "!", "আশ্চর্যবোধক চিহ্ন" to "!"
    )
    private val ENGLISH = mapOf(
        "comma" to ",",
        "full stop" to ".",
        "colon" to ":",
        "semicolon" to ";", "semi colon" to ";",
        "question mark" to "?",
        "exclamation mark" to "!"
    )
    private val MARKS = (BANGLA + ENGLISH).mapKeys { normalize(it.key) }

    /** The mark for [utterance], or null when it is ordinary speech. */
    fun markFor(utterance: String): String? =
        MARKS[normalize(utterance.trim().trimEnd('.', '।').trim())]

    // The recognizer may send ড় and য় as one code point or as letter + nukta.
    private fun normalize(text: String): String = text
        .replace("\u09DC", "\u09A1\u09BC")
        .replace("\u09DF", "\u09AF\u09BC")
        .lowercase()
}
