package com.codepotro.borno.feature.ime.translit

import com.codepotro.borno.feature.ime.NativeEngine

/**
 * Device side of [SwadhinSmartMatchCore]: a Bengali word counts as real when it is in the Swadhin word
 * lists or in the Bengali dictionary. Results for the last few spellings are remembered because the
 * keyboard asks for the same spelling several times per keystroke.
 */
object SwadhinSmartMatch {
    private val cache = object : LinkedHashMap<String, SwadhinSmartMatchCore.Result>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, SwadhinSmartMatchCore.Result>?): Boolean =
            size > 64
    }

    private fun isKnownExact(word: String): Boolean =
        SwadhinLexicon.containsWord(word) || (NativeEngine.isAvailable() && NativeEngine.isWord(word, "bn"))

    private fun isKnown(word: String): Boolean {
        if (isKnownExact(word)) return true
        val split = SwadhinSmartMatchCore.splitNukta(word)
        return split != word && isKnownExact(split)
    }

    @Synchronized
    fun resolve(raw: String, base: String, avro: String? = null): SwadhinSmartMatchCore.Result {
        val key = "$raw\u0000$base\u0000${avro.orEmpty()}"
        cache[key]?.let { return it }
        val result = try {
            SwadhinSmartMatchCore.resolve(raw, base, ::isKnown, avro)
        } catch (_: Throwable) {
            SwadhinSmartMatchCore.Result(null, emptyList())
        }
        cache[key] = result
        return result
    }
}
