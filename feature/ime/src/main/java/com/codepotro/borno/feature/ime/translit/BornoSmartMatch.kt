package com.codepotro.borno.feature.ime.translit

import com.codepotro.borno.feature.ime.NativeEngine

/**
 * Device side of [BornoSmartMatchCore]: a Bengali word counts as real when it is in the Borno+ word
 * lists or in the Bengali dictionary. Results for the last few spellings are remembered because the
 * keyboard asks for the same spelling several times per keystroke.
 */
object BornoSmartMatch {
    private val cache = object : LinkedHashMap<String, BornoSmartMatchCore.Result>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, BornoSmartMatchCore.Result>?): Boolean =
            size > 64
    }

    private fun isKnownExact(word: String): Boolean =
        BornoLexicon.containsWord(word) || (NativeEngine.isAvailable() && NativeEngine.isWord(word, "bn"))

    private fun isKnown(word: String): Boolean {
        if (isKnownExact(word)) return true
        val split = BornoSmartMatchCore.splitNukta(word)
        return split != word && isKnownExact(split)
    }

    @Synchronized
    fun resolve(raw: String, base: String, avro: String? = null): BornoSmartMatchCore.Result {
        val key = "$raw\u0000$base\u0000${avro.orEmpty()}"
        cache[key]?.let { return it }
        val result = try {
            BornoSmartMatchCore.resolve(raw, base, ::isKnown, avro)
        } catch (_: Throwable) {
            BornoSmartMatchCore.Result(null, emptyList())
        }
        cache[key] = result
        return result
    }
}
