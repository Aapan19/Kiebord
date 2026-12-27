package com.codepotro.borno.feature.ime.spell

import android.content.Context
import com.codepotro.borno.data.dictionary.PersonalDictionaryRepository
import com.codepotro.borno.data.dictionary.UserDictionaryRepository
import com.codepotro.borno.feature.ime.NativeEngine

internal object SpellRulesLoader {
    /** Loads the word lists, so call it off the main thread. Null when they could not be loaded. */
    fun load(context: Context): SpellRules? {
        val app = context.applicationContext
        // Created first: it reads its file in the background while the large word lists load.
        val personal = PersonalDictionaryRepository.getInstance(app)
        NativeEngine.ensureInitialized(app, "bn")
        NativeEngine.ensureInitialized(app, "en")
        // Without the word lists every word would look wrong, so mark nothing.
        if (!NativeEngine.isAvailable()) return null

        val userWords = HashSet<String>()
        personal.getAllEntries().forEach { userWords.add(SpellRules.normalize(it.word)) }
        // Asked live, because it reads its file in the background.
        val learned = UserDictionaryRepository.getInstance(app)

        return SpellRules(
            isBanglaWord = { NativeEngine.isDictionaryWord(it, "bn") },
            isEnglishWord = { NativeEngine.isDictionaryWord(it, "en") },
            englishCandidates = { NativeEngine.querySuggestions(it, "en", 12) },
            isUserWord = { SpellRules.normalize(it) in userWords },
            isLearnedWord = { word -> SpellRules.forms(word).any(learned::isLearned) }
        )
    }
}
