package com.codepotro.borno.feature.ime.voice

/** Reads the event lines of the offline recognizer. */
object OfflineTranscript {
    /** [final]: the words will not change any more. */
    data class Piece(val text: String, val final: Boolean)

    // The engine does not know that "।" ends a sentence and adds its own full stop: "।." or "?.".
    private val EXTRA_STOP = Regex("([।۔。？！؟?!])(\\s*\\.)+(?=\\s|$)")
    private val STOP_BEFORE_DARI = Regex("\\.+\\s*(?=।)")
    // Bengali, Assamese and Hindi sentences end with a dari, whatever the model wrote.
    private val FULL_STOP_AFTER_INDIC = Regex("(?<=[\\u0900-\\u0963\\u0966-\\u09FF])\\.(?=\\s|$)")
    private const val STOPS = "।.۔。 "

    fun clean(text: String): String = text.trim()
        .replace(EXTRA_STOP, "$1")
        .replace(STOP_BEFORE_DARI, "")
        .replace(FULL_STOP_AFTER_INDIC, "।")

    // marks of scripts that are never part of a word or a number
    private val SCRIPT_MARKS = Regex("[।॥۔。？！、，؟،؛…¿¡]+")
    // these also sit inside numbers (2.5, 10:30, 1,000), so only the ones ending a word go
    private val END_MARKS = Regex("[.,?!;:]+(?=[\\s\"'”’»)\\]]|$)")
    private val SPACES = Regex(" {2,}")

    /** The words without the marks the model guessed, for those who dictate their own. */
    fun unpunctuated(text: String): String = text
        .replace(SCRIPT_MARKS, "")
        .replace(END_MARKS, "")
        .replace(SPACES, " ")
        .trim()

    fun parse(events: String): List<Piece> = events.lineSequence().mapNotNull { line ->
        val final = when {
            line.startsWith("C\t") -> true
            line.startsWith("P\t") -> false
            else -> return@mapNotNull null
        }
        val text = clean(line.substring(2))
        // a full stop on its own only repeats the one already written
        if (text.all { it in STOPS }) null else Piece(text, final)
    }.toList()
}
