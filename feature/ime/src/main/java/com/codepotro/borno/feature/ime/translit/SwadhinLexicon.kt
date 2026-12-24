package com.codepotro.borno.feature.ime.translit

import android.content.Context
import java.io.IOException
import java.util.Locale

/**
 * Fast whole-word dictionary for the Swadhin layout.
 *
 * Banglish variants are case-sensitive because capital letters can distinguish
 * phonetic spellings. English pronunciation entries are matched case-insensitively.
 */
internal class SwadhinLexiconIndex {
    // Most spellings map to one word. Store that word directly and allocate a
    // list only for the relatively few spellings that genuinely have collisions.
    private val banglish = HashMap<String, Any>(360_000)
    private val englishPronunciations = HashMap<String, String>(8_192)
    private val wordPool = HashMap<String, String>(60_000)

    private fun pooledWord(word: String): String =
        wordPool.getOrPut(word) { word }

    fun addBanglishMapping(raw: String, bengaliWord: String) {
        if (raw.isBlank() || bengaliWord.isBlank()) return
        val word = pooledWord(bengaliWord)
        when (val existing = banglish[raw]) {
            null -> banglish[raw] = word
            is String -> if (existing != word) banglish[raw] = arrayListOf(existing, word)
            is MutableList<*> -> {
                @Suppress("UNCHECKED_CAST")
                val candidates = existing as MutableList<String>
                if (word !in candidates) candidates.add(word)
            }
        }
    }

    /** Replace a key's candidate list with an explicitly curated priority order. */
    fun setBanglishCandidates(raw: String, candidates: List<String>) {
        if (raw.isBlank()) return
        val unique = candidates.filter { it.isNotBlank() }.distinct().map(::pooledWord)
        if (unique.isNotEmpty()) banglish[raw] = ArrayList(unique)
    }

    fun addEnglishPronunciation(raw: String, bengaliPronunciation: String) {
        if (raw.isBlank() || bengaliPronunciation.isBlank()) return
        val key = raw.lowercase(Locale.ROOT)
        englishPronunciations.putIfAbsent(key, pooledWord(bengaliPronunciation))
    }

    @Suppress("UNCHECKED_CAST")
    private fun asCandidateList(value: Any): List<String> = when (value) {
        is String -> java.util.Collections.singletonList(value)
        is List<*> -> value as List<String>
        else -> emptyList()
    }

    private fun findBanglishValue(raw: String): Any? =
        banglish[raw] ?: if (raw.length > 1 && raw[0].isUpperCase()) {
            banglish[raw.replaceFirstChar { it.lowercase(Locale.ROOT) }]
        } else {
            null
        }

    /**
     * Resolve only the first candidate without allocating a temporary list.
     * Used by the per-keystroke composing path.
     */
    fun primary(raw: String): String? {
        if (raw.isBlank()) return null
        val stored = findBanglishValue(raw)
        when (stored) {
            is String -> return stored
            is List<*> -> return stored.firstOrNull() as? String
        }
        return if (raw.length >= 3) englishPronunciation(raw) else null
    }

    fun englishPronunciation(raw: String): String? =
        if (raw.isBlank()) null else englishPronunciations[raw.lowercase(Locale.ROOT)]

    /**
     * Banglish word variants come first; English pronunciation is appended only
     * for longer words. Very short inputs stay with phonetic typing because
     * entries such as "a" and "i" collide with core Swadhin vowel keys.
     */
    fun lookup(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        // Sentence-start capitalization may change only the first character.
        // Keep interior capitals intact because they can encode different sounds.
        val stored = findBanglishValue(raw)
        val banglishMatches = stored?.let(::asCandidateList)
        val englishMatch = if (raw.length >= 3) englishPronunciation(raw) else null

        if (banglishMatches == null || banglishMatches.isEmpty()) {
            return if (englishMatch == null) emptyList() else listOf(englishMatch)
        }
        if (englishMatch == null || englishMatch in banglishMatches) {
            return banglishMatches
        }
        return banglishMatches + englishMatch
    }

    fun containsWord(word: String): Boolean = wordPool.containsKey(word)

    fun banglishKeyCount(): Int = banglish.size
    fun englishKeyCount(): Int = englishPronunciations.size
}

object SwadhinLexicon {
    private const val VARIANT_PART_COUNT = 12
    @Volatile private var index: SwadhinLexiconIndex? = null

    val isLoaded: Boolean
        get() = index != null

    /**
     * Load once, off the keyboard's main thread. The small TSV parts are split
     * to keep repository assets and Android asset reads manageable.
     */
    @Synchronized
    fun initialize(context: Context): Boolean {
        if (index != null) return true
        val loadedIndex = SwadhinLexiconIndex()
        return try {
            // Geographic spellings are loaded first so their standard local names
            // take priority over generic phonetic approximations (e.g. tangail -> টাঙ্গাইল).
            context.assets.open("dictionaries/swadhin_geography.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    parseMappingLine(line)?.let { (raw, word) ->
                        loadedIndex.addBanglishMapping(raw, word)
                    }
                }
            }
            // Expanded user-supplied vocabulary is loaded before generic phonetic variants
            // so curated Bengali words remain the primary candidate when spellings overlap.
            for (name in listOf(
                "dictionaries/swadhin_user_00.tsv",
                "dictionaries/swadhin_user_01.tsv",
                "dictionaries/swadhin_user_02.tsv",
                "dictionaries/swadhin_extra_common.tsv"
            )) {
                context.assets.open(name).bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.forEach { line ->
                        parseMappingLine(line)?.let { (raw, word) ->
                            loadedIndex.addBanglishMapping(raw, word)
                        }
                    }
                }
            }
            for (part in 0 until VARIANT_PART_COUNT) {
                val assetName = "dictionaries/swadhin_variants_${part.toString().padStart(2, '0')}.tsv"
                context.assets.open(assetName).bufferedReader(Charsets.UTF_8).useLines { lines ->
                    lines.forEach { line ->
                        parseMappingLine(line)?.let { (raw, word) ->
                            loadedIndex.addBanglishMapping(raw, word)
                        }
                    }
                }
            }
            // Spellings such as korbo also get করবো (the বো/লো ending many people write). It is only
            // ever an extra candidate behind the existing ones, so it is loaded after all other parts.
            context.assets.open("dictionaries/swadhin_verb_o.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    parseMappingLine(line)?.let { (raw, word) ->
                        loadedIndex.addBanglishMapping(raw, word)
                    }
                }
            }
            context.assets.open("dictionaries/swadhin_english.tsv").bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.forEach { line ->
                    parseMappingLine(line)?.let { (raw, word) ->
                        loadedIndex.addEnglishPronunciation(raw, word)
                    }
                }
            }
            // Explicit pronunciation overrides are applied last so broad/generated
            // dictionary rows cannot replace the intended Swadhin candidate order.
            val curatedCandidates = mapOf(
                "release" to listOf("রিলিজ"),
                "ri" to listOf("রি", "ঋ", "রী"),
                "rI" to listOf("রি", "ঋ", "রী"),
                "ekoi" to listOf("একই"),
                "tintai" to listOf("তিনটাই"),
                "tinTai" to listOf("তিনটাই"),
                "tInTai" to listOf("তিনটাই")
            )
            curatedCandidates.forEach { (raw, candidates) ->
                loadedIndex.setBanglishCandidates(raw, candidates)
            }
            index = loadedIndex
            true
        } catch (_: IOException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun primary(raw: String): String? =
        index?.primary(raw)

    fun englishPronunciation(raw: String): String? =
        index?.englishPronunciation(raw)

    fun lookup(raw: String): List<String> =
        index?.lookup(raw).orEmpty()

    /** True when [word] is a Bengali word of the Swadhin word lists. */
    fun containsWord(word: String): Boolean =
        index?.containsWord(word) == true

    internal fun parseMappingLine(line: String): Pair<String, String>? {
        val trimmed = line.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("#")) return null
        val separator = trimmed.indexOf('\t')
        if (separator <= 0 || separator == trimmed.lastIndex) return null
        val raw = trimmed.substring(0, separator).trim()
        val word = trimmed.substring(separator + 1).trim()
        return if (raw.isNotEmpty() && word.isNotEmpty()) raw to word else null
    }
}
