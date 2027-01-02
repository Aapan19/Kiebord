package com.codepotro.borno.feature.ime.voice

import java.text.Normalizer

/**
 * Turns a spoken punctuation name into its mark. Names that are also ordinary words (দাড়ি, কমা) only
 * count when the phrase is nothing but the name, so that "দাম কমা" stays as words. Names nobody writes
 * out (question mark, full stop) also count at the end of a phrase.
 */
object VoicePunctuation {
    private val BANGLA = mapOf(
        "দাড়ি" to "।", "দাঁড়ি" to "।", "দারি" to "।",
        "দাড়ী" to "।", "দাঁড়ী" to "।", "দারী" to "।", "ডারি" to "।", "ডাড়ি" to "।",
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

    /** The words of a phrase and the mark said after them, if any. */
    data class Spoken(val text: String, val mark: String?)

    // Bangla recognizers write "question mark" in many ways: কোশ্চেন, কুশ্চেন, কুশন, কোয়েশ্চন ... মার্ক
    private val QUESTION_MARK = Regex(
        "ক[োুৌ]?(\u09AF\u09BC?ে?)?[শসষ]্?[চছ]?[েো]?[নণ]মার্?ক"
    )
    private val EXCLAMATION_MARK = Regex("এক?্?স?ক্ল[্\u09AFাে]*মেশ[নণ]মার্?ক")

    private val AT_END = listOf("question mark", "exclamation mark", "full stop", "ফুল স্টপ", "সেমিকোলন", "semicolon")
        .map { normalize(it) }.toSet()

    private const val LONGEST_NAME = 3 // words

    private fun trimmed(text: String) = text.trim().trimEnd('.', '।', '?', '!', ',').trim()

    /** The mark for [utterance], or null when it is ordinary speech. */
    fun markFor(utterance: String): String? {
        val name = normalize(trimmed(utterance))
        return MARKS[name] ?: englishName(name)
    }

    private fun englishName(name: String): String? = when {
        QUESTION_MARK.matches(name) -> "?"
        EXCLAMATION_MARK.matches(name) -> "!"
        else -> null
    }

    fun split(utterance: String): Spoken {
        markFor(utterance)?.let { return Spoken("", it) }
        val words = trimmed(utterance).split(Regex("\\s+"))
        for (count in minOf(LONGEST_NAME, words.size - 1) downTo 1) {
            val name = normalize(words.takeLast(count).joinToString(""))
            val mark = englishName(name) ?: MARKS[name]?.takeIf { name in AT_END }
            if (mark != null) return Spoken(words.dropLast(count).joinToString(" "), mark)
        }
        return Spoken(utterance, null)
    }

    // Recognizers split compound names ("বিস্ময় বোধক") and may send ড় and য় as one code point
    // or as letter + nukta, so spaces, hyphens and that difference are ignored.
    private fun normalize(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC)
        .filterNot { it.isWhitespace() || it == '-' || it == '\u200C' || it == '\u200D' }
        .replace("\u09DC", "\u09A1\u09BC")
        .replace("\u09DF", "\u09AF\u09BC")
        .lowercase()
}
