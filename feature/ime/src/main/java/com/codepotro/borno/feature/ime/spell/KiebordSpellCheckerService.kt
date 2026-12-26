package com.codepotro.borno.feature.ime.spell

import android.service.textservice.SpellCheckerService
import android.util.LruCache
import android.view.textservice.SuggestionsInfo
import android.view.textservice.TextInfo
import com.codepotro.borno.data.dictionary.PersonalDictionaryRepository
import com.codepotro.borno.data.dictionary.UserDictionaryRepository
import com.codepotro.borno.feature.ime.NativeEngine
import com.codepotro.borno.feature.ime.translit.SwadhinLexicon
import java.util.Optional
import kotlinx.coroutines.runBlocking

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
            val context = applicationContext
            // Created first: it reads its file in the background while the large word lists load.
            val personal = PersonalDictionaryRepository.getInstance(context)
            NativeEngine.ensureInitialized(context, "bn")
            NativeEngine.ensureInitialized(context, "en")
            val lexiconReady = SwadhinLexicon.initialize(context)
            // Without the word lists every word would look wrong, so mark nothing.
            if (!lexiconReady || !NativeEngine.isAvailable()) return

            val userWords = HashSet<String>()
            val learnedWords = HashSet<String>()
            personal.getAllEntries()
                .forEach { userWords.add(SpellRules.normalize(it.word)) }
            val learned = UserDictionaryRepository.getInstance(context)
            runBlocking { learned.awaitLoaded() }
            learned.getAllLearnedWords(Int.MAX_VALUE)
                .forEach { learnedWords.add(SpellRules.normalize(it)) }

            rules = SpellRules(
                isBanglaWord = { SwadhinLexicon.containsWord(it) || NativeEngine.isDictionaryWord(it, "bn") },
                isEnglishWord = { NativeEngine.isDictionaryWord(it, "en") },
                englishCandidates = { NativeEngine.querySuggestions(it, "en", 12) },
                isUserWord = { SpellRules.normalize(it) in userWords },
                isLearnedWord = { it in learnedWords },
                isCommonWord = { SwadhinLexicon.containsWord(it) }
            )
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
