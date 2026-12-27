package com.codepotro.borno.feature.ime.spell

/** Result of checking one unknown word. [confident] means a common Bangla spelling mix-up explains it. */
data class SpellResult(val suggestions: List<String>, val confident: Boolean)

/**
 * Offline spelling rules used by the system spell checker.
 *
 * A word is reported only when it is unknown AND a close known word exists, so that names and
 * words missing from the word lists are left alone as far as possible.
 */
class SpellRules(
    private val isBanglaWord: (String) -> Boolean,
    private val isEnglishWord: (String) -> Boolean,
    private val englishCandidates: (String) -> List<String>,
    private val isUserWord: (String) -> Boolean = { false },
    private val isLearnedWord: (String) -> Boolean = { false },
    /** Words of the hand-checked list; they are offered before others. */
    private val isCommonWord: (String) -> Boolean = { false }
) {

    /** Returns null when the word should not be marked. */
    fun check(word: String, limit: Int = 4): SpellResult? {
        val trimmed = word.trim { !it.isLetter() && !isBanglaChar(it) }
        if (trimmed.length < 2 || trimmed != word.trim() || isUserWord(trimmed)) return null
        return when {
            trimmed.all(::isBanglaChar) -> checkBangla(normalize(trimmed), limit)
            trimmed.all { it in 'a'..'z' || it in 'A'..'Z' } -> checkEnglish(trimmed, limit)
            else -> null
        }
    }

    /** Says why [check] answers as it does; used by the spelling test page. */
    fun explain(word: String): String {
        val result = check(word)
        if (result != null) return "Misspelled. Suggestions: " + result.suggestions.joinToString(", ")
        val clean = normalize(word.trim())
        return when {
            isUserWord(clean) -> "Not marked: in your personal dictionary"
            clean.all(::isBanglaChar) && forms(clean).any(isBanglaWord) -> "Correct: in the word list"
            clean.all(::isBanglaChar) && knownWithSuffix(clean) -> "Correct: known word with an ending"
            isLearnedWord(clean) -> "Not marked: learned from your typing"
            else -> "Not marked: no close word found, or it is fine"
        }
    }

    private fun known(word: String): Boolean =
        forms(word).any { isBanglaWord(it) || isUserWord(it) }

    /**
     * True for a known word, or one followed by endings in the order Bangla puts them:
     * classifier (টা, গুলো), then case (র, কে, তে), then emphasis (ই, ও).
     */
    private fun knownWithSuffix(word: String): Boolean {
        fun strip(words: List<String>, endings: List<String>) = words + words.flatMap { w ->
            endings.filter { w.length - it.length >= 2 && w.endsWith(it) }.map { w.dropLast(it.length) }
        }
        return strip(strip(strip(listOf(word), EMPHASIS), CASE_ENDINGS), CLASSIFIERS).any(::known)
    }

    /** Frequent misspellings that the large word list wrongly contains, or that need two edits. */
    private fun commonMistake(word: String): String? {
        for ((wrong, right) in MISTAKES) {
            if (word == wrong) return right
            if (word.startsWith(wrong)) {
                val fixed = right + word.substring(wrong.length)
                if (knownWithSuffix(fixed)) return fixed
            }
        }
        return null
    }

    private fun checkBangla(word: String, limit: Int): SpellResult? {
        if (word.any { it in '০'..'৯' }) return null
        commonMistake(word)?.let { return SpellResult(listOf(it), true) }
        if (knownWithSuffix(word)) return null

        fun matches(candidates: Sequence<String>) =
            candidates.filter { it != word && it.length > 1 && known(it) }

        val once = confusions(word).distinct().toList()
        var found = matches(once.asSequence()).toList()
        if (found.size < limit) {
            // Two mix-ups in one word, e.g. চাডে for চাঁদে.
            found = (found + matches(once.asSequence().flatMap { confusions(it) })).distinct()
        }
        found = found.sortedByDescending { candidate -> forms(candidate).any(isCommonWord) }
        val confident = found.isNotEmpty()

        if (word.length >= 4 && found.size < limit) {
            found = (found + matches(edits(word))).distinct()
        }
        if (found.isEmpty()) return null
        // A word the keyboard learned from typing may still be a habitual misspelling, so it only
        // overrules the weaker, any-letter matches.
        if (!confident && isLearnedWord(word)) return null
        return SpellResult(found.take(limit), confident)
    }

    private fun checkEnglish(word: String, limit: Int): SpellResult? {
        // Names and abbreviations are usually capitalised; leave them alone.
        if (word.length < 3 || word.any { it.isUpperCase() }) return null
        if (isEnglishWord(word)) return null
        val maxDistance = if (word.length >= 5) 2 else 1
        val found = englishCandidates(word)
            .filter { it != word && editDistance(word, it.lowercase()) <= maxDistance }
            .distinct()
        if (found.isEmpty()) return null
        return SpellResult(found.take(limit), editDistance(word, found.first().lowercase()) == 1)
    }

    companion object {
        private val WORD = Regex("""[^\s.,!?;:।॥"()\[\]{}<>…“”/|\\=+*_~\-–—]+""")

        /**
         * Places of the words in a sentence. The spell checker splits sentences itself, because
         * Android's own splitting left some Bangla words unchecked on a phone.
         */
        fun wordRanges(text: String): List<IntRange> = WORD.findAll(text).mapNotNull { match ->
            var start = match.range.first
            var end = match.range.last
            while (start <= end && text[start] in QUOTES) start++
            while (end >= start && text[end] in QUOTES) end--
            if (start <= end) start..end else null
        }.toList()

        private const val QUOTES = "'‘’"

        fun isBanglaChar(c: Char): Boolean = c in '\u0980'..'\u09FF' || c == '\u200C' || c == '\u200D'

        /** One spelling for letters that Unicode can encode in two ways. */
        fun normalize(word: String): String = word
            .replace("\u09DC", "\u09A1\u09BC")
            .replace("\u09DD", "\u09A2\u09BC")
            .replace("\u09DF", "\u09AF\u09BC")
            .replace("\u09C7\u09BE", "\u09CB")
            .replace("\u09C7\u09D7", "\u09CC")
            .replace("\u200C", "")
            .replace("\u200D", "")

        /** Word lists use either encoding of ড় ঢ় য়, so both are looked up. */
        fun forms(word: String): List<String> {
            val composed = word
                .replace("\u09A1\u09BC", "\u09DC")
                .replace("\u09A2\u09BC", "\u09DD")
                .replace("\u09AF\u09BC", "\u09DF")
            return if (composed == word) listOf(word) else listOf(word, composed)
        }

        private val EMPHASIS = listOf("ই", "ও", "ো", "নি").map(::normalize)
        private val CASE_ENDINGS = listOf("কে", "র", "ের", "ে", "তে", "য়", "য়ের", "এ").map(::normalize)
        private val CLASSIFIERS =
            listOf("গুলো", "গুলি", "দের", "টা", "টি", "টুকু", "খানা", "রা", "এরা").map(::normalize)

        private val MISTAKES = listOf(
            "ব্যাবহার" to "ব্যবহার", "ব্যাথা" to "ব্যথা", "ব্যাক্তি" to "ব্যক্তি", "ব্যাবসা" to "ব্যবসা",
            "ব্যাস্ত" to "ব্যস্ত", "পাখী" to "পাখি", "বাড়ী" to "বাড়ি", "সরকারী" to "সরকারি",
            "মুহুর্ত" to "মুহূর্ত", "শুন্য" to "শূন্য", "পুরষ্কার" to "পুরস্কার", "আবিস্কার" to "আবিষ্কার",
            "নমষ্কার" to "নমস্কার", "আকাংখা" to "আকাঙ্ক্ষা", "দারিদ্রতা" to "দারিদ্র্য"
        ).map { normalize(it.first) to normalize(it.second) }

        // Consonant mix-ups come first so their suggestions lead. The last pairs are the usual slips
        // of phonetic typing (d/D, t/T, n/l).
        private val GROUPS = listOf(
            listOf("শ", "ষ", "স"), listOf("ন", "ণ"), listOf("জ", "য"), listOf("ত", "ৎ"),
            listOf("র", "\u09A1\u09BC", "\u09A2\u09BC"), listOf("ঙ", "ং"),
            listOf("ি", "ী"), listOf("ু", "ূ"), listOf("ই", "ঈ"), listOf("উ", "ঊ"),
            listOf("ড", "দ"), listOf("ট", "ত"), listOf("ঠ", "থ"), listOf("ঢ", "ধ"), listOf("ন", "ল")
        )

        private fun confusions(word: String): Sequence<String> = sequence {
            for (group in GROUPS) {
                for (from in group) {
                    var at = word.indexOf(from)
                    while (at >= 0) {
                        for (to in group) {
                            if (to != from) yield(word.substring(0, at) + to + word.substring(at + from.length))
                        }
                        at = word.indexOf(from, at + 1)
                    }
                }
            }
            for (i in word.indices) {
                if (word[i] == 'ঁ') yield(word.removeRange(i, i + 1))
                else yield(word.substring(0, i + 1) + 'ঁ' + word.substring(i + 1))
            }
        }

        private const val SIGNS = "ািীুূৃেৈোৌ্ংঃ"
        private const val LETTERS = "অআইঈউঊঋএঐওঔকখগঘঙচছজঝঞটঠডঢণতথদধনপফবভমযরলশষসহৎ"

        /** All words one edit away, the likelier slips (vowel signs, missed keys) first. */
        private fun edits(word: String): Sequence<String> = sequence {
            for (i in 0..word.length) for (c in SIGNS) yield(word.substring(0, i) + c + word.substring(i))
            for (i in word.indices) yield(word.removeRange(i, i + 1))
            for (i in 0 until word.length - 1) {
                yield(word.substring(0, i) + word[i + 1] + word[i] + word.substring(i + 2))
            }
            for (i in word.indices) for (c in SIGNS + LETTERS) yield(word.substring(0, i) + c + word.substring(i + 1))
            for (i in 0..word.length) for (c in LETTERS) yield(word.substring(0, i) + c + word.substring(i))
        }

        /** Edit distance where swapping two neighbouring letters counts once. */
        fun editDistance(a: String, b: String): Int {
            val d = Array(a.length + 1) { IntArray(b.length + 1) }
            for (i in 0..a.length) d[i][0] = i
            for (j in 0..b.length) d[0][j] = j
            for (i in 1..a.length) for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
                }
            }
            return d[a.length][b.length]
        }
    }
}
