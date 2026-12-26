package com.codepotro.borno.feature.ime.spell

import android.content.Context
import com.codepotro.borno.data.dictionary.PersonalDictionaryRepository
import com.codepotro.borno.data.dictionary.UserDictionaryRepository
import com.codepotro.borno.feature.ime.NativeEngine
import com.codepotro.borno.feature.ime.translit.SwadhinLexicon
import kotlinx.coroutines.runBlocking

internal object SpellRulesLoader {
    /** Loads the word lists, so call it off the main thread. Null when they could not be loaded. */
    fun load(context: Context): SpellRules? {
        val app = context.applicationContext
        // Created first: it reads its file in the background while the large word lists load.
        val personal = PersonalDictionaryRepository.getInstance(app)
        NativeEngine.ensureInitialized(app, "bn")
        NativeEngine.ensureInitialized(app, "en")
        val lexiconReady = SwadhinLexicon.initialize(app)
        // Without the word lists every word would look wrong, so mark nothing.
        if (!lexiconReady || !NativeEngine.isAvailable()) return null

        val userWords = HashSet<String>()
        val learnedWords = HashSet<String>()
        personal.getAllEntries().forEach { userWords.add(SpellRules.normalize(it.word)) }
        val learned = UserDictionaryRepository.getInstance(app)
        runBlocking { learned.awaitLoaded() }
        learned.getAllLearnedWords(Int.MAX_VALUE)
            .forEach { learnedWords.add(SpellRules.normalize(it)) }

        return SpellRules(
            isBanglaWord = { SwadhinLexicon.containsWord(it) || NativeEngine.isDictionaryWord(it, "bn") },
            isEnglishWord = { NativeEngine.isDictionaryWord(it, "en") },
            englishCandidates = { NativeEngine.querySuggestions(it, "en", 12) },
            isUserWord = { SpellRules.normalize(it) in userWords },
            isLearnedWord = { it in learnedWords },
            isCommonWord = { SwadhinLexicon.containsWord(it) }
        )
    }
}
