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
        "বিস্ময়বোধক" to "!", "বিস্ময়বোধক চিহ্ন" to "!", "বিস্ময়সূচক" to "!", "বিস্ময়সূচক চিহ্ন" to "!",
        "আশ্চর্যবোধক" to "!", "আশ্চর্যবোধক চিহ্ন" to "!",
        "হাইফেন" to "-",
        "ড্যাশ" to "—", "ড্যাস" to "—",
        "স্ল্যাশ" to "/", "স্ল্যাস" to "/",
        // English names said while typing Bangla come back in Bengali letters
        "ফুল স্টপ" to ".",
        "কোশ্চেন মার্ক" to "?", "কোশ্চন মার্ক" to "?", "কোয়েশ্চেন মার্ক" to "?", "কোয়েশ্চন মার্ক" to "?",
        "কুয়েশ্চন মার্ক" to "?", "কুয়েশ্চেন মার্ক" to "?",
        "এক্সক্লেমেশন মার্ক" to "!", "এক্সক্ল্যামেশন মার্ক" to "!", "এক্সক্লামেশন মার্ক" to "!"
    )
    private val ENGLISH = mapOf(
        "comma" to ",",
        "full stop" to ".",
        "colon" to ":",
        "semicolon" to ";", "semi colon" to ";",
        "question mark" to "?",
        "exclamation mark" to "!",
        "hyphen" to "-",
        "dash" to "—",
        "slash" to "/"
    )
    private val MARKS = (BANGLA + ENGLISH).mapKeys { normalize(it.key) }

    /** The mark for [utterance], or null when it is ordinary speech. */
    fun markFor(utterance: String): String? =
        MARKS[normalize(utterance.trim().trimEnd('.', '।', '?', '!', ',').trim())]

    // Recognizers split compound names ("বিস্ময় বোধক") and may send ড় and য় as one code point
    // or as letter + nukta, so spaces, hyphens and that difference are ignored.
    private fun normalize(text: String): String = text
        .filterNot { it.isWhitespace() || it == '-' || it == '\u200C' || it == '\u200D' }
        .replace("\u09DC", "\u09A1\u09BC")
        .replace("\u09DF", "\u09AF\u09BC")
        .lowercase()
}
