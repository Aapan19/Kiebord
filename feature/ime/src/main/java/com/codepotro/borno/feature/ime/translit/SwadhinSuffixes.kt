package com.codepotro.borno.feature.ime.translit

/**
 * Swadhin only. Builds "listed word + ending" candidates, so that amarta offers আমারটা and normali
 * offers নরমালি although the word lists only have the stem. Pure logic, no Android.
 */
object SwadhinSuffixes {
    /**
     * [needsConsonant]: the ending is a vowel sign, so it only fits a stem ending in a consonant.
     * [clear]: long and unambiguous enough to lead when nothing better is known.
     */
    private class Ending(
        val latin: String,
        val bangla: String,
        val needsConsonant: Boolean = false,
        val clear: Boolean = false
    )

    private val ENDINGS = listOf(
        Ending("gulote", "গুলোতে", clear = true), Ending("gulor", "গুলোর", clear = true),
        Ending("guloke", "গুলোকে", clear = true), Ending("gulo", "গুলো", clear = true),
        Ending("guli", "গুলি", clear = true), Ending("gula", "গুলা", clear = true),
        Ending("tuku", "টুকু", clear = true), Ending("khana", "খানা", clear = true),
        Ending("tate", "টাতে", clear = true), Ending("take", "টাকে", clear = true),
        Ending("tar", "টার", clear = true), Ending("Tar", "টার", clear = true),
        Ending("tai", "টাই", clear = true), Ending("Tai", "টাই", clear = true),
        Ending("tao", "টাও", clear = true), Ending("Tao", "টাও", clear = true),
        Ending("der", "দের", clear = true),
        Ending("ta", "টা", clear = true), Ending("Ta", "টা", clear = true),
        Ending("ti", "টি", clear = true), Ending("Ti", "টি", clear = true),
        Ending("te", "তে"), Ending("ke", "কে"), Ending("ra", "রা"),
        Ending("er", "ের", needsConsonant = true),
        Ending("i", "ি", needsConsonant = true), Ending("i", "ই"),
        Ending("e", "ে", needsConsonant = true),
        Ending("o", "ও"), Ending("r", "র")
    )

    private const val MAX_STEM_WORDS = 2
    private const val MIN_CLEAR_STEM = 4
    private const val MAX_I_FORMS = 4

    class Candidate(val word: String, val clear: Boolean)

    /** [lookup] gives the listed Bangla words of a spelling, best first. */
    fun compose(raw: String, lookup: (String) -> List<String>): List<Candidate> {
        val out = LinkedHashMap<String, Candidate>()
        for (ending in ENDINGS) {
            if (!raw.endsWith(ending.latin)) continue
            val stem = raw.dropLast(ending.latin.length)
            // short endings on short stems make mostly nonsense
            if (stem.length < if (ending.latin.length == 1) 3 else 2) continue
            for (word in lookup(stem).take(MAX_STEM_WORDS)) {
                if (word.isEmpty() || word.any { it !in '\u0980'..'\u09FF' }) continue
                if (ending.needsConsonant && !endsWithConsonant(word)) continue
                val joined = word + ending.bangla
                out.getOrPut(joined) { Candidate(joined, ending.clear && stem.length >= MIN_CLEAR_STEM) }
            }
        }
        return out.values.toList()
    }

    /**
     * The engine reads a consonant + "oi" as ৈ (bolaroi -> বলারৈ), but it is very often the word
     * followed by ই (বলারই). Gives those readings for every such spelling, in the order of the
     * stem's own words. [stemWords] gives the Bangla spellings of the part before "oi".
     */
    fun endingWithI(raw: String, stemWords: (String) -> List<String>): List<String> {
        if (!raw.endsWith("oi")) return emptyList()
        val stem = raw.dropLast(2)
        val last = stem.lastOrNull()?.lowercaseChar() ?: return emptyList()
        if (last !in 'a'..'z' || last in "aeiou") return emptyList()
        return stemWords(stem)
            .filter { word -> word.isNotEmpty() && word.all { it in '\u0980'..'\u09FF' } }
            .filter { endsWithConsonant(it) || it.last() in "ংঃৎ" }
            .map { it + "ই" }
            .distinct()
            .take(MAX_I_FORMS)
    }

    private fun endsWithConsonant(word: String): Boolean {
        val last = word.last()
        // the nukta follows its consonant when ড় ঢ় য় are written as two code points
        return last in '\u0995'..'\u09B9' || last in '\u09DC'..'\u09DF' || last == '\u09BC'
    }
}
