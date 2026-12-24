package com.codepotro.borno.feature.ime.translit

/**
 * Swadhin only. Pure logic (no Android) that helps words the Swadhin word lists do not contain.
 *
 * It never touches a word that is already known: callers only use it when the spelling has no
 * word-list entry, and [resolve] does nothing when the engine's own result is already a real word.
 * Otherwise it tries a small, bounded set of spelling alternatives of the engine result and keeps
 * only those that are real Bengali words ([isKnown]); an unverified guess is never promoted.
 */
object SwadhinSmartMatchCore {
    class Result(val primary: String?, val extras: List<String>)

    private val EMPTY = Result(null, emptyList())

    private val LETTER_NAMES = mapOf(
        'A' to "এ", 'B' to "বি", 'C' to "সি", 'D' to "ডি", 'E' to "ই", 'F' to "এফ",
        'G' to "জি", 'H' to "এইচ", 'I' to "আই", 'J' to "জে", 'K' to "কে", 'L' to "এল",
        'M' to "এম", 'N' to "এন", 'O' to "ও", 'P' to "পি", 'Q' to "কিউ", 'R' to "আর",
        'S' to "এস", 'T' to "টি", 'U' to "ইউ", 'V' to "ভি", 'W' to "ডাবলিউ", 'X' to "এক্স",
        'Y' to "ওয়াই", 'Z' to "জেড"
    )

    private const val VOWEL_LETTERS = "aeiouyAEIOUY"

    /** BNP -> বিএনপি. Only for 2-5 letter all-capital input; [lowerNoVowel] covers bnp/ncp style. */
    fun acronym(raw: String): Pair<String, Boolean>? {
        if (raw.length !in 2..5) return null
        if (raw.any { it !in 'A'..'Z' && it !in 'a'..'z' }) return null
        val allUpper = raw.all { it in 'A'..'Z' }
        val lowerNoVowel = raw.all { it in 'a'..'z' } && raw.none { it in VOWEL_LETTERS } && raw.length >= 3
        if (!allUpper && !lowerNoVowel) return null
        val sb = StringBuilder()
        for (c in raw) sb.append(LETTER_NAMES[c.uppercaseChar()] ?: return null)
        return sb.toString() to allUpper
    }

    /** [guard]: if the typed text contains one of these capital letters the user meant it, so the rule is skipped. */
    private class Rule(val from: String, val to: String, val cost: Int, val guard: String = "")

    private val RULES: List<Rule> = buildList {
        // oi / ou typed for "o" + "i" / "u" (এখনই, সবই): ৈ -> ই, ৌ -> উ
        add(Rule("ৈ", "ই", 1)); add(Rule("ৌ", "উ", 1))
        add(Rule("ঐ", "অই", 1)); add(Rule("ঔ", "অউ", 1))
        // "ri" after a consonant is ্রি (রাত্রি), not ৃ; word-initial ঋ stays handled elsewhere
        add(Rule("ৃ", "্রি", 1)); add(Rule("ঋ", "রি", 1))
        // vowel + vowel needs য় in between: দেখিআ -> দেখিয়া
        for (k in listOf("ি", "ী", "ু", "ূ", "ো", "ে")) {
            add(Rule(k + "আ", k + "য়া", 1)); add(Rule(k + "এ", k + "য়ে", 1)); add(Rule(k + "ও", k + "য়ো", 1))
        }
        // spelling pairs people mix up
        add(Rule("ছ", "চ", 1, "C")); add(Rule("চ", "ছ", 1, "C"))
        add(Rule("শ", "স", 1, "S")); add(Rule("স", "শ", 1, "S")); add(Rule("ষ", "শ", 1, "S")); add(Rule("শ", "ষ", 1, "S"))
        add(Rule("ষ", "স", 1, "S")); add(Rule("স", "ষ", 1, "S"))
        add(Rule("ন", "ণ", 1, "N")); add(Rule("ণ", "ন", 1, "N"))
        add(Rule("ি", "ী", 1, "I")); add(Rule("ী", "ি", 1, "I")); add(Rule("ু", "ূ", 1, "U")); add(Rule("ূ", "ু", 1, "U"))
        add(Rule("ই", "ঈ", 1, "I")); add(Rule("ঈ", "ই", 1, "I")); add(Rule("উ", "ঊ", 1, "U")); add(Rule("ঊ", "উ", 1, "U"))
        add(Rule("জ", "য", 1, "YZ")); add(Rule("য", "জ", 1, "YZ"))
        add(Rule("ড়", "র", 1, "R")); add(Rule("র", "ড়", 1, "R"))
        add(Rule("ঙ্", "ং", 1)); add(Rule("ং", "ঙ্", 1)); add(Rule("ঙ", "ং", 1))
        add(Rule("স্থ", "স্ত", 1)); add(Rule("স্ত", "স্থ", 1))
        add(Rule("ৎ", "ত", 1, "T")); add(Rule("ত", "ৎ", 1, "T"))
        // capital/small letter confusions (ghotikay -> ঘটিকায়)
        add(Rule("ত", "ট", 2, "T")); add(Rule("ট", "ত", 2, "T")); add(Rule("থ", "ঠ", 2, "T")); add(Rule("ঠ", "থ", 2, "T"))
        add(Rule("দ", "ড", 2, "D")); add(Rule("ড", "দ", 2, "D")); add(Rule("ধ", "ঢ", 2, "D")); add(Rule("ঢ", "ধ", 2, "D"))
        // a hasanta the engine put in is often not wanted (আপ্নি -> আপনি)
        add(Rule("্", "", 1))
        // chh typed as ছহ, kh/gh/th/dh/bh/ph/jh/ch with an extra হ
        for (c in listOf("ছ", "খ", "ঘ", "থ", "ধ", "ভ", "ফ", "ঝ", "ঠ", "ঢ", "চ")) add(Rule(c + "হ", c, 1))
        // s / sh typed where ছ was meant (নেছারাবাদ) and cch (আচ্ছাদন, ইচ্ছা)
        add(Rule("স", "ছ", 2, "S")); add(Rule("শ", "ছ", 2, "S"))
        add(Rule("ছ", "চ্ছ", 1))
        // oo / u typed for ু
        add(Rule("ও", "ু", 1, "O"))
        // a typed for the "অ্যা" sound (ব্যাংকক, ব্যাট)
        add(Rule("া", "্যা", 2))
        // word-end clusters (ঘনত্ব, সত্ত্ব)
        add(Rule("ত", "ত্ব", 1)); add(Rule("ত", "ত্ত", 2))
        // a ^ typed for chandrabindu
        add(Rule("^", "ঁ", 1))
        // gyani / gnani typed for জ্ঞানী: গ্য and গ্ন are read as জ্ঞ (only when the engine's spelling is not a word)
        add(Rule("গ্য", "জ্ঞ", 2)); add(Rule("গ্ন", "জ্ঞ", 2))
    }

    /** য় ড় ঢ় may be one letter or letter + nukta; word lists use the one-letter form. */
    /**
     * Typing aa, ii or uu for a long vowel (gaan, paani, puliish). Swadhin gives the doubled
     * letter no meaning, so the word is read again with a single letter. Null when nothing changes.
     */
    fun collapseLongVowels(raw: String): String? {
        if (!(raw.contains("aa") || raw.contains("ii") || raw.contains("uu"))) return null
        val out = raw.replace("aa", "a").replace("ii", "i").replace("uu", "u")
        return out.takeIf { it != raw && it.isNotEmpty() }
    }

    fun normalizeNukta(w: String): String =
        if (w.indexOf('\u09BC') < 0) w
        else w.replace("\u09AF\u09BC", "\u09DF").replace("\u09A1\u09BC", "\u09DC").replace("\u09A2\u09BC", "\u09DD")

    /** The same letters written as letter + nukta, because some word-list rows use that form. */
    fun splitNukta(w: String): String =
        w.replace("\u09DF", "\u09AF\u09BC").replace("\u09DC", "\u09A1\u09BC").replace("\u09DD", "\u09A2\u09BC")


    private fun isCons(c: Char): Boolean =
        c in '\u0995'..'\u09B9' || c == '\u09DC' || c == '\u09DD' || c == '\u09DF'

    /** Changes that depend on where in the word a letter is: (word, cost). */
    private fun positional(word: String, raw: String, noCapitalGuess: Boolean): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        val n = word.length
        for (i in 0 until n) {
            val c = word[i]
            // o typed for the ো sound (তমার -> তোমার): after a consonant that has no vowel sign yet
            if (isCons(c) && 'O' !in raw && (i + 1 == n || isCons(word[i + 1]))) {
                out.add(word.substring(0, i + 1) + "ো" + word.substring(i + 1) to 1)
            }
            // reph: র before a consonant (শারশা -> শার্শা)
            if (c == 'র' && i + 1 < n && isCons(word[i + 1])) {
                out.add(word.substring(0, i + 1) + "্" + word.substring(i + 1) to 1)
            }
            // chandrabindu after a letter or vowel sign (খুটিনাটি -> খুঁটিনাটি)
            if (c != 'ঁ' && c != '্' && (i + 1 == n || word[i + 1] != 'ঁ')) {
                out.add(word.substring(0, i + 1) + "ঁ" + word.substring(i + 1) to 2)
            }
            // doubled consonant (সত্য ... ), only the very common ones
            if (c in "কতনমলচজটডদপবসশ" && (i + 1 >= n || word[i + 1] != '্') && (i == 0 || word[i - 1] != '্')) {
                out.add(word.substring(0, i + 1) + "্" + c + word.substring(i + 1) to 2)
            }
        }
        return out
    }

    private const val MAX_COST = 3
    private const val MAX_FRONTIER = 600
    private const val MAX_RESULTS = 4

    private val SUFFIXES = listOf(
        "গুলোকে", "গুলোর", "গুলো", "গুলি", "দের", "েরা", "ের", "কে", "রা", "টা", "টি", "তে", "য়", "ে", "ও", "ই", "র"
    )

    /** Written-style (সাধু) verb endings: দেখ + িয়া, উঠ + িলেন. The stem itself must be a listed word. */
    private val VERB_ENDINGS = listOf(
        "িয়া", "িয়াছে", "িয়াছেন", "িয়াছিল", "িয়াছিলেন", "িলেন", "িলাম", "িলে", "িল", "িব", "িবে", "িবেন", "িতে",
        "িতেছে", "িতেছেন", "িতেছি", "িতেছিল", "িতেছিলেন", "িতাম", "িত", "িতেন", "িও"
    )

    /** A stem plus a normal ending counts as a word, so inflected forms can be recognised. */
    fun isKnownWithSuffix(word: String, isKnown: (String) -> Boolean): Boolean {
        if (isKnown(word)) return true
        for (s in SUFFIXES) {
            if (word.length > s.length + 1 && word.endsWith(s) && isKnown(word.dropLast(s.length))) return true
        }
        for (s in VERB_ENDINGS) {
            if (word.length > s.length + 1 && word.endsWith(s) && isKnown(word.dropLast(s.length))) return true
        }
        return false
    }

    /**
     * আর + ও, প্রাসঙ্গিক + ই: a word with ও / ই joined on. Offered only as an extra, never promoted,
     * because the same change turns many ordinary unknown words into other words.
     */
    fun joinedEnding(base: String, isKnown: (String) -> Boolean): List<String> {
        if (base.length < 2) return emptyList()
        val out = ArrayList<String>()
        for (c in listOf(base + "ও", base + "ই", if (base.endsWith("ি")) base.dropLast(1) + "ই" else null)) {
            if (c != null && isKnown(c)) out.add(normalizeNukta(c))
        }
        return out
    }

    /** Spelling alternatives of [base] that are real words, best (fewest changes) first. */
    fun validatedVariants(base: String, raw: String, isKnown: (String) -> Boolean): List<String> {
        if (base.isEmpty()) return emptyList()
        // an explicit "rri" is ঋ on purpose, so the ঋ -> রি rules are skipped for it
        val explicitRri = raw.contains("rri")
        val rules = RULES.filter { r ->
            r.guard.none { it in raw } && !(explicitRri && (r.from == "ঋ" || r.from == "ৃ"))
        }
        val seen = HashSet<String>()
        seen.add(base)
        var frontier = listOf(base to 0)
        val found = ArrayList<Pair<String, Int>>()
        while (frontier.isNotEmpty()) {
            val next = ArrayList<Pair<String, Int>>()
            for ((word, cost) in frontier) {
                for (rule in rules) {
                    val c = cost + rule.cost
                    if (c > MAX_COST) continue
                    var from = word.indexOf(rule.from)
                    while (from >= 0) {
                        val candidate = word.substring(0, from) + rule.to + word.substring(from + rule.from.length)
                        if (seen.add(candidate)) {
                            if (isKnown(candidate)) {
                                found.add(candidate to c * 2)
                            } else if (c <= 1 && isKnownWithSuffix(candidate, isKnown)) {
                                // stem + ending is trusted only for a single change; a longer chain of
                                // guesses has to be a whole listed word
                                found.add(candidate to c * 2 + 3)
                            }
                            if (next.size < MAX_FRONTIER) next.add(candidate to c)
                        }
                        from = word.indexOf(rule.from, from + 1)
                    }
                }
                for ((candidate, gc) in positional(word, raw, true)) {
                    val c = cost + gc
                    if (c > MAX_COST || !seen.add(candidate)) continue
                    if (isKnown(candidate)) {
                        found.add(candidate to c * 2)
                    } else if (c <= 1 && isKnownWithSuffix(candidate, isKnown)) {
                        found.add(candidate to c * 2 + 3)
                    }
                    if (next.size < MAX_FRONTIER) next.add(candidate to c)
                }
                if (seen.size > 4000) break
            }
            frontier = next
        }
        // a plain final ো (valo -> ভালো)
        if (base.isNotEmpty() && base.last() in 'ক'..'হ' && seen.add(base + "ো") && isKnown(base + "ো")) {
            found.add(base + "ো" to 2)
        }
        return found.sortedBy { it.second }.map { normalizeNukta(it.first) }.distinct().take(MAX_RESULTS)
    }

    /** দেখিআ -> দেখিয়া, কেএ -> কেয়ে: null when there is nothing to fix. */
    fun glideFix(word: String): String? {
        var out = word
        for (k in listOf("ি", "ী", "ু", "ূ", "ো", "ে")) {
            out = out.replace(k + "আ", k + "য়া").replace(k + "এ", k + "য়ে")
        }
        return if (out == word) null else normalizeNukta(out)
    }

    /** The Abhro (Avro) engine's result is usable only when it is plain Bengali text. */
    private fun usableAbhro(avro: String?, base: String): String? {
        if (avro.isNullOrEmpty() || avro == base) return null
        if (avro.any { it in 'A'..'Z' || it in 'a'..'z' || it == '^' || it == ':' }) return null
        return avro
    }

    /**
     * [raw] is the typed Latin text, [base] the Swadhin engine's own Bengali result for it and
     * [avro] the Abhro form of the same text. Returns what to promote (primary) and extra
     * candidates to append after it.
     *
     * Order of preference once the word lists have nothing: Abhro form when it is a real word,
     * then verified pronunciation-style spellings, then (only when nothing could be verified and
     * the engine result is not a real word either) the plain Abhro form.
     */
    fun resolve(
        raw: String,
        base: String,
        isKnown: (String) -> Boolean,
        avro: String? = null,
        avroFirstWhenBothKnown: Boolean = false,
        avroWhenUnverified: Boolean = false
    ): Result {
        if (raw.length < 2 || base.isEmpty()) return EMPTY
        val acr = acronym(raw)
        val normalized: (String) -> Boolean = { isKnown(normalizeNukta(it)) }
        val abhro = usableAbhro(avro, base)
        val abhroKnown = abhro != null && isKnownWithSuffix(abhro, normalized)
        // a single letter (ঐ, ও) is a complete answer, not a misspelling
        val baseKnown = base.length <= 1 || isKnownWithSuffix(base, normalized)
        val joined = if (raw.length >= 3) joinedEnding(base, normalized) else emptyList()
        if (baseKnown) {
            val extras = ArrayList<String>()
            if (abhro != null && abhroKnown) {
                if (avroFirstWhenBothKnown) return Result(abhro, listOfNotNull(base, acr?.first))
                extras.add(abhro)
            }
            extras.addAll(joined)
            acr?.let { extras.add(it.first) }
            return if (extras.isEmpty()) EMPTY else Result(null, extras)
        }
        val extras = ArrayList<String>()
        var primary: String? = null
        if (acr != null && acr.second) primary = acr.first
        if (abhro != null && abhroKnown) {
            if (primary == null) primary = abhro else extras.add(abhro)
        }
        if (raw.length >= 3) {
            for (v in validatedVariants(base, raw, normalized)) {
                if (primary == null) primary = v else if (v != primary) extras.add(v)
            }
        }
        // nothing verified: a vowel straight after a vowel sign always needs য় between them
        // (dekhia -> দেখিয়া, never দেখিআ), so that one fix is safe without a word-list check
        if (primary == null) glideFix(base)?.let { primary = it }
        if (primary == null && abhro != null && avroWhenUnverified) primary = abhro
        extras.addAll(joined)
        if (acr != null && primary != acr.first) extras.add(0, acr.first)
        if (primary == null && extras.isEmpty()) return EMPTY
        // the engine's own spelling stays visible right after a promoted word
        if (primary != null && base != primary && !base.any { it in 'A'..'Z' || it in 'a'..'z' }) extras.add(0, base)
        return Result(primary, extras.distinct())
    }
}
