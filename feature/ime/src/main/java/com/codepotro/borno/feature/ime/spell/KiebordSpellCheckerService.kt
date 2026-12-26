package com.codepotro.borno.feature.ime.spell

import android.service.textservice.SpellCheckerService
import android.util.LruCache
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import java.util.Optional

/**
 * Android system spell checker for Bangla and English. Works fully offline with the keyboard's
 * own word lists; the checked text is neither stored nor sent anywhere.
 */
class KiebordSpellCheckerService : SpellCheckerService() {

    override fun createSession(): Session = SpellSession()

    private inner class SpellSession : Session() {
        private var rules: SpellRules? = null
        private val cache = LruCache<String, Optional<SpellResult>>(500)

        /** Runs on a background thread of the framework, so loading the word lists here is safe. */
        override fun onCreate() {
            rules = SpellRulesLoader.load(applicationContext)
        }

        override fun onGetSuggestions(textInfo: TextInfo?, suggestionsLimit: Int): SuggestionsInfo {
            val word = textInfo?.text?.toString().orEmpty()
            val checker = rules
            if (checker == null || word.isBlank()) return SuggestionsInfo(0, emptyArray())
            val result = (cache.get(word) ?: Optional.ofNullable(checker.check(word)).also { cache.put(word, it) })
                .orElse(null) ?: return SuggestionsInfo(0, emptyArray())
            var attributes = SuggestionsInfo.RESULT_ATTR_LOOKS_LIKE_TYPO
            if (result.confident) attributes = attributes or SuggestionsInfo.RESULT_ATTR_HAS_RECOMMENDED_SUGGESTIONS
            val limit = suggestionsLimit.coerceAtLeast(1)
            return SuggestionsInfo(attributes, result.suggestions.take(limit).toTypedArray())
        }
    }
}
