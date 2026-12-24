package com.codepotro.borno.common.model

/**
 * The স্বাধীন layout used to be called Borno+ inside the app (id "bn_borno"). Saved settings,
 * language packs and backups made before the rename still carry the old ids, so anything that
 * reads an id from outside the code passes it through [canonical] first.
 * The original বর্ণ ফোনেটিক (bn_borno_phonetic) is a different layout and is never renamed.
 */
object LegacyLayoutIds {
    const val OLD_SWADHIN = "bn_borno"
    const val OLD_SWADHIN_SYMBOLS = "bn_borno_symbols"
    const val SWADHIN = "bn_swadhin"
    const val SWADHIN_SYMBOLS = "bn_swadhin_symbols"

    fun canonical(id: String): String = when (id) {
        OLD_SWADHIN -> SWADHIN
        OLD_SWADHIN_SYMBOLS -> SWADHIN_SYMBOLS
        else -> id
    }

    fun canonicalOrNull(id: String?): String? = id?.let { canonical(it) }

    fun canonicalAll(ids: Collection<String>): Set<String> = ids.mapTo(LinkedHashSet()) { canonical(it) }

    /** Old key "pref_extra_row_bn_borno_x" -> "pref_extra_row_bn_swadhin_x"; other keys come back unchanged. */
    fun canonicalKeyName(name: String): String = when {
        name == "pref_borno_remember_suggestion_choice" -> "pref_swadhin_remember_suggestion_choice"
        name.startsWith("pref_extra_row_bn_borno_symbols_") -> "pref_extra_row_bn_swadhin_symbols_" + name.removePrefix("pref_extra_row_bn_borno_symbols_")
        name.startsWith("pref_extra_row_bn_borno_") && !name.startsWith("pref_extra_row_bn_borno_phonetic") ->
            "pref_extra_row_bn_swadhin_" + name.removePrefix("pref_extra_row_bn_borno_")
        else -> name
    }
}
