package com.codepotro.borno.feature.ime.spell

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpellRulesTest {
    private val bangla = setOf("দেখা", "চাঁদে", "চাদে", "কলসি", "মিনি", "মিলিয়ে", "ব্যবহার", "ভুল", "বাংলাদেশ", "পড়াশোনা", "আমাদের", "বই", "লাগব", "শুধু").map(SpellRules::normalize).toSet()
    private val english = setOf("the", "hello", "keyboard")
    private val rules = SpellRules(
        isBanglaWord = { SpellRules.normalize(it) in bangla },
        isEnglishWord = { it in english },
        englishCandidates = { listOf("hello", "the", "keyboard") },
        isUserWord = { it == "স্বাধীনতম" }
    )

    @Test
    fun commonMixUpsAreSuggestedConfidently() {
        for ((wrong, right) in listOf("ভূল" to "ভুল", "বাংলাদেস" to "বাংলাদেশ", "সুধু" to "শুধু", "পড়াসোনা" to "পড়াশোনা")) {
            val result = rules.check(wrong)!!
            assertEquals(SpellRules.normalize(right), result.suggestions.first())
            assertTrue(result.confident)
        }
    }

    @Test
    fun knownWordsSuffixesAndUserWordsAreNotMarked() {
        listOf("ভুল", "বইগুলো", "বইটার", "বাংলাদেশের", "লাগবো", "স্বাধীনতম", "২০২৬", "ক").forEach {
            assertNull(it, rules.check(it))
        }
    }

    @Test
    fun bothEncodingsOfRaWithDotAreAccepted() {
        assertNull(rules.check("প\u09DCাশোনা"))
        assertNull(rules.check("প\u09A1\u09BCাশোনা"))
    }

    @Test
    fun unknownWordWithoutACloseMatchIsLeftAlone() {
        assertNull(rules.check("ঝকমকিয়ে"))
    }

    @Test
    fun missedLetterIsSuggested() {
        assertEquals("আমাদের", rules.check("আমাদর")!!.suggestions.first())
    }

    @Test
    fun englishTyposAreMarkedButNamesAreNot() {
        assertEquals("hello", rules.check("helo")!!.suggestions.first())
        assertNull(rules.check("Helo"))
        assertNull(rules.check("hello"))
        assertNull(rules.check("abc123"))
    }

    @Test
    fun aLearnedMisspellingWithAKnownMixUpIsStillMarked() {
        val learned = SpellRules(
            isBanglaWord = { SpellRules.normalize(it) in bangla },
            isEnglishWord = { false },
            englishCandidates = { emptyList() },
            isLearnedWord = { it == "ভূল" || it == "আমাদর" }
        )
        assertEquals("ভুল", learned.check("ভূল")!!.suggestions.first())
        assertNull(learned.check("আমাদর"))
    }

    @Test
    fun reportedMisspellingsAreMarked() {
        for ((wrong, right) in listOf(
            "ডেখা" to "দেখা", "ব্যাবহার" to "ব্যবহার", "কলশি" to "কলসি",
            "মিনিয়ে" to "মিলিয়ে", "ব্যাবহারের" to "ব্যবহারের"
        )) {
            val result = rules.check(wrong)!!
            assertEquals(SpellRules.normalize(right), result.suggestions.first())
            assertTrue(result.confident)
        }
        assertTrue(SpellRules.normalize("চাঁদে") in rules.check("চাডে")!!.suggestions)
    }

    @Test
    fun sentencesAreSplitIntoWholeWords() {
        val text = "ব্যাথা পাখী, ডেখা। 'don't' (কলশি)-মিনিয়ে\nশুন্য"
        assertEquals(
            listOf("ব্যাথা", "পাখী", "ডেখা", "don't", "কলশি", "মিনিয়ে", "শুন্য"),
            SpellRules.wordRanges(text).map { text.substring(it) }
        )
    }

    @Test
    fun swappedLettersCountAsOneEdit() {
        assertEquals(1, SpellRules.editDistance("teh", "the"))
    }
}
