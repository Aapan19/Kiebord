package com.codepotro.borno.feature.ime.voice

/** Reads the event lines of the offline recognizer. */
object OfflineTranscript {
    /** [final]: the words will not change any more. */
    data class Piece(val text: String, val final: Boolean)

    private val FULL_STOP_AFTER_BANGLA = Regex("(?<=[\\u0980-\\u09FF])\\.(?=\\s|$)")

    fun parse(events: String): List<Piece> = events.lineSequence().mapNotNull { line ->
        val final = when {
            line.startsWith("C\t") -> true
            line.startsWith("P\t") -> false
            else -> return@mapNotNull null
        }
        // Bengali sentences end with a dari, whatever the model wrote.
        val text = line.substring(2).trim().replace(FULL_STOP_AFTER_BANGLA, "।")
        if (text.isEmpty()) null else Piece(text, final)
    }.toList()
}
